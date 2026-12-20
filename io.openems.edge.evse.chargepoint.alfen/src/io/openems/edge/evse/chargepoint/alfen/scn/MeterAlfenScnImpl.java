package io.openems.edge.evse.chargepoint.alfen.scn;

import static io.openems.edge.common.channel.ChannelUtils.setValue;
import static io.openems.edge.common.event.EdgeEventConstants.TOPIC_CYCLE_BEFORE_PROCESS_IMAGE;
import static io.openems.edge.evse.chargepoint.alfen.AlfenConverters.IGNORE_NAN;
import static io.openems.edge.evse.chargepoint.alfen.AlfenConverters.IGNORE_NAN_AND_SCALE_FACTOR_3;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_POWER_L1;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_POWER_L2;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_POWER_L3;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.CURRENT_L1;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.CURRENT_L2;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.CURRENT_L3;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.VOLTAGE_L1;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.VOLTAGE_L2;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.VOLTAGE_L3;
import static org.osgi.service.component.annotations.ConfigurationPolicy.REQUIRE;
import static org.osgi.service.component.annotations.ReferenceCardinality.MANDATORY;
import static org.osgi.service.component.annotations.ReferenceCardinality.OPTIONAL;
import static org.osgi.service.component.annotations.ReferencePolicy.DYNAMIC;
import static org.osgi.service.component.annotations.ReferencePolicy.STATIC;
import static org.osgi.service.component.annotations.ReferencePolicyOption.GREEDY;

import java.util.List;

import org.osgi.service.component.ComponentContext;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Deactivate;
import org.osgi.service.component.annotations.Modified;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.event.Event;
import org.osgi.service.event.EventHandler;
import org.osgi.service.event.propertytypes.EventTopics;
import org.osgi.service.metatype.annotations.Designate;

import io.openems.common.exceptions.OpenemsError.OpenemsNamedException;
import io.openems.common.referencetarget.GenerateTargetsFromReferences;
import io.openems.common.types.MeterType;
import io.openems.edge.bridge.modbus.api.AbstractOpenemsModbusComponent;
import io.openems.edge.bridge.modbus.api.BridgeModbus;
import io.openems.edge.bridge.modbus.api.ModbusComponent;
import io.openems.edge.bridge.modbus.api.ModbusProtocol;
import io.openems.edge.bridge.modbus.api.element.FloatDoublewordElement;
import io.openems.edge.bridge.modbus.api.element.StringWordElement;
import io.openems.edge.bridge.modbus.api.element.UnsignedDoublewordElement;
import io.openems.edge.bridge.modbus.api.element.UnsignedWordElement;
import io.openems.edge.bridge.modbus.api.task.FC3ReadRegistersTask;
import io.openems.edge.common.channel.IntegerReadChannel;
import io.openems.edge.common.component.ComponentManager;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.taskmanager.Priority;
import io.openems.edge.meter.api.ElectricityMeter;
import io.openems.edge.meter.api.PhaseRotation;
import io.openems.edge.timedata.api.Timedata;
import io.openems.edge.timedata.api.TimedataProvider;
import io.openems.edge.timedata.api.utils.CalculateEnergyFromPower;

@Designate(ocd = Config.class, factory = true)
@Component(//
		name = "Meter.Alfen.Scn", //
		immediate = true, //
		configurationPolicy = REQUIRE //
)
@EventTopics({ //
		TOPIC_CYCLE_BEFORE_PROCESS_IMAGE, //
})
@GenerateTargetsFromReferences("Modbus")
public class MeterAlfenScnImpl extends AbstractOpenemsModbusComponent
		implements MeterAlfenScn, ElectricityMeter, OpenemsComponent, ModbusComponent, TimedataProvider, EventHandler {

	/** The Channels of one phase; all of them refer to the (rotated) grid phase. */
	private record Phase(ElectricityMeter.ChannelId voltage, ElectricityMeter.ChannelId current,
			ElectricityMeter.ChannelId activePower) {
	}

	private static final List<Phase> PHASES = List.of(//
			new Phase(VOLTAGE_L1, CURRENT_L1, ACTIVE_POWER_L1), //
			new Phase(VOLTAGE_L2, CURRENT_L2, ACTIVE_POWER_L2), //
			new Phase(VOLTAGE_L3, CURRENT_L3, ACTIVE_POWER_L3));

	@Reference
	private ComponentManager componentManager;

	@Reference(policy = DYNAMIC, policyOption = GREEDY, cardinality = OPTIONAL)
	private volatile Timedata timedata;

	@Override
	@Reference(policy = STATIC, policyOption = GREEDY, cardinality = MANDATORY, //
			target = "(&(id=${config.modbus_id})(enabled=true))")
	protected void setModbus(BridgeModbus modbus) {
		super.setModbus(modbus);
	}

	private Config config;
	private CalculateEnergyFromPower calculateProductionEnergy;
	private CalculateEnergyFromPower calculateConsumptionEnergy;

	public MeterAlfenScnImpl() {
		super(//
				OpenemsComponent.ChannelId.values(), //
				ModbusComponent.ChannelId.values(), //
				ElectricityMeter.ChannelId.values(), //
				MeterAlfenScn.ChannelId.values() //
		);
		ElectricityMeter.calculateAverageVoltageFromPhases(this);
		ElectricityMeter.calculateSumCurrentFromPhases(this);
		ElectricityMeter.calculateSumActivePowerFromPhases(this);
	}

	@Activate
	private void activate(ComponentContext context, Config config) {
		this.config = config;
		this.calculateProductionEnergy = new CalculateEnergyFromPower(this,
				ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, this.componentManager.getClock());
		this.calculateConsumptionEnergy = new CalculateEnergyFromPower(this,
				ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, this.componentManager.getClock());
		super.activate(context, config.id(), config.alias(), config.enabled(), config.modbusUnitId());
	}

	@Modified
	private void modified(ComponentContext context, Config config) {
		this.config = config;
		super.modified(context, config.id(), config.alias(), config.enabled(), config.modbusUnitId());
	}

	@Override
	@Deactivate
	protected void deactivate() {
		super.deactivate();
	}

	@Override
	protected ModbusProtocol defineModbusProtocol() {
		final var pr = this.getPhaseRotation();
		return new ModbusProtocol(this, //
				// SCN registers of the Alfen station (Unit-ID 200)
				new FC3ReadRegistersTask(1400, Priority.HIGH, //
						m(MeterAlfenScn.ChannelId.SCN_NAME, new StringWordElement(1400, 4)), //
						m(MeterAlfenScn.ChannelId.NUMBER_OF_SOCKETS, new UnsignedWordElement(1404)), //
						m(pr.channelCurrentL1(), new FloatDoublewordElement(1405), IGNORE_NAN_AND_SCALE_FACTOR_3), //
						m(pr.channelCurrentL2(), new FloatDoublewordElement(1407), IGNORE_NAN_AND_SCALE_FACTOR_3), //
						m(pr.channelCurrentL3(), new FloatDoublewordElement(1409), IGNORE_NAN_AND_SCALE_FACTOR_3), //
						m(MeterAlfenScn.ChannelId.ACTUAL_MAX_CURRENT_L1, new FloatDoublewordElement(1411), IGNORE_NAN), //
						m(MeterAlfenScn.ChannelId.ACTUAL_MAX_CURRENT_L2, new FloatDoublewordElement(1413), IGNORE_NAN), //
						m(MeterAlfenScn.ChannelId.ACTUAL_MAX_CURRENT_L3, new FloatDoublewordElement(1415), IGNORE_NAN), //
						m(MeterAlfenScn.ChannelId.MAX_CURRENT_L1, new FloatDoublewordElement(1417), IGNORE_NAN), //
						m(MeterAlfenScn.ChannelId.MAX_CURRENT_L2, new FloatDoublewordElement(1419), IGNORE_NAN), //
						m(MeterAlfenScn.ChannelId.MAX_CURRENT_L3, new FloatDoublewordElement(1421), IGNORE_NAN), //
						m(MeterAlfenScn.ChannelId.MAX_CURRENT_VALID_TIME_L1, new UnsignedDoublewordElement(1423)), //
						m(MeterAlfenScn.ChannelId.MAX_CURRENT_VALID_TIME_L2, new UnsignedDoublewordElement(1425)), //
						m(MeterAlfenScn.ChannelId.MAX_CURRENT_VALID_TIME_L3, new UnsignedDoublewordElement(1427)), //
						m(MeterAlfenScn.ChannelId.SAFE_CURRENT, new FloatDoublewordElement(1429), IGNORE_NAN), //
						m(MeterAlfenScn.ChannelId.MAX_CURRENT_ENABLED, new UnsignedWordElement(1431))));
	}

	@Override
	public void handleEvent(Event event) {
		if (!this.isEnabled()) {
			return;
		}
		switch (event.getTopic()) {
		case TOPIC_CYCLE_BEFORE_PROCESS_IMAGE -> {
			this.calculateVoltagesAndPower();
			this.calculateEnergy();
		}
		}
	}

	/**
	 * The SCN registers provide currents only. Calculates the active power per
	 * phase as voltage x current, using the voltages of the configured voltage
	 * meter or - per phase, if not available - the nominal voltage.
	 */
	private void calculateVoltagesAndPower() {
		final var voltageMeter = this.getVoltageMeter();
		final var nominalVoltage = this.config.nominalVoltage() * 1000; // [mV]
		var isFallback = false;
		for (var phase : PHASES) {
			Integer voltage = null;
			if (voltageMeter != null) {
				IntegerReadChannel voltageChannel = voltageMeter.channel(phase.voltage());
				voltage = voltageChannel.value().get();
			}
			if (voltage == null) {
				voltage = nominalVoltage;
				isFallback = true;
			}
			IntegerReadChannel currentChannel = this.channel(phase.current());
			setValue(this, phase.voltage(), voltage);
			setValue(this, phase.activePower(), calculateActivePower(voltage, currentChannel.getNextValue().get()));
		}
		setValue(this, MeterAlfenScn.ChannelId.VOLTAGE_SOURCE_FALLBACK, isFallback);
	}

	/**
	 * The SCN registers provide no energy. Calculates the energy from the active
	 * power calculated in this cycle.
	 */
	private void calculateEnergy() {
		final var activePower = this.getActivePowerChannel().getNextValue().get();
		if (activePower == null) {
			this.calculateProductionEnergy.update(null);
			this.calculateConsumptionEnergy.update(null);
		} else if (activePower >= 0) {
			this.calculateProductionEnergy.update(activePower);
			this.calculateConsumptionEnergy.update(0);
		} else {
			this.calculateProductionEnergy.update(0);
			this.calculateConsumptionEnergy.update(-activePower);
		}
	}

	/**
	 * Gets the configured voltage meter.
	 *
	 * @return the {@link ElectricityMeter}; null if not configured or not available
	 */
	private ElectricityMeter getVoltageMeter() {
		final var id = this.config.voltageMeter_id();
		if (id == null || id.isBlank() || id.equals(this.id())) {
			return null;
		}
		try {
			return this.componentManager.getComponent(id) instanceof ElectricityMeter meter ? meter : null;
		} catch (OpenemsNamedException e) {
			return null; // not available; use the nominal voltage
		}
	}

	/**
	 * Calculates the active power of one phase. This is actually the apparent
	 * power, as the SCN registers provide no power factor.
	 *
	 * @param voltage the voltage [mV]
	 * @param current the current [mA]; possibly null
	 * @return the active power [W]; null if the current is unknown
	 */
	private static Integer calculateActivePower(int voltage, Integer current) {
		if (current == null) {
			return null;
		}
		return (int) Math.round((double) voltage * current / 1_000_000);
	}

	@Override
	public MeterType getMeterType() {
		return this.config.type();
	}

	@Override
	public PhaseRotation getPhaseRotation() {
		return this.config.phaseRotation();
	}

	@Override
	public Timedata getTimedata() {
		return this.timedata;
	}

	@Override
	public String debugLog() {
		return "L:" + this.getActivePower().asString();
	}
}
