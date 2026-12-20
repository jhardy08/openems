package io.openems.edge.evse.chargepoint.alfen.scn;

import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_POWER;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_POWER_L1;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_POWER_L2;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_POWER_L3;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.CURRENT;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.CURRENT_L1;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.CURRENT_L2;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.CURRENT_L3;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.VOLTAGE_L1;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.VOLTAGE_L2;
import static io.openems.edge.meter.api.ElectricityMeter.ChannelId.VOLTAGE_L3;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.openems.common.test.TimeLeapClock;
import io.openems.common.types.ChannelAddress;
import io.openems.edge.bridge.modbus.api.ModbusComponent;
import io.openems.edge.bridge.modbus.test.DummyModbusBridge;
import io.openems.edge.common.test.AbstractComponentTest.TestCase;
import io.openems.edge.common.test.ComponentTest;
import io.openems.edge.common.test.DummyComponentManager;
import io.openems.edge.meter.api.PhaseRotation;
import io.openems.edge.meter.test.DummyElectricityMeter;
import io.openems.edge.timedata.test.DummyTimedata;

public class MeterAlfenScnImplTest {

	/**
	 * Prepares a {@link ComponentTest} with realistic SCN registers: 16 A on L1,
	 * 10.5 A on L2 and 0 A on L3.
	 *
	 * @param sut              the system under test
	 * @param componentManager the {@link DummyComponentManager}
	 * @param timedata         the {@link DummyTimedata}
	 * @param config           the {@link MyConfig}
	 * @return the prepared ComponentTest
	 * @throws Exception on error
	 */
	private static ComponentTest prepareTest(MeterAlfenScnImpl sut, DummyComponentManager componentManager,
			DummyTimedata timedata, MyConfig config) throws Exception {
		return new ComponentTest(sut) //
				.addReference("componentManager", componentManager) //
				.addReference("timedata", timedata) //
				.addReference("setModbus", new DummyModbusBridge("modbus0") //
						.withRegisters(1400, new int[] { 0x5343, 0x4E31, 0x0000, 0x0000 }) // SCN_NAME "SCN1"
						.withRegisters(1404, new int[] { 0x0002 }) // NUMBER_OF_SOCKETS
						.withRegistersFloat32(1405, 16.0f /* A */) // CURRENT_L1
						.withRegistersFloat32(1407, 10.5f /* A */) // CURRENT_L2
						.withRegistersFloat32(1409, 0.0f /* A */) // CURRENT_L3
						.withRegistersFloat32(1411, 32.0f, 32.0f, 32.0f) // ACTUAL_MAX_CURRENT_L1..L3
						.withRegistersFloat32(1417, 25.0f, 25.0f, 25.0f) // MAX_CURRENT_L1..L3
						.withRegisters(1423, new int[] { 0x0000, 0x012C, 0x0000, 0x012C, 0x0000, 0x012C }) // 300 s
						.withRegistersFloat32(1429, 6.0f /* A */) // SAFE_CURRENT
						.withRegisters(1431, new int[] { 0x0001 })) // MAX_CURRENT_ENABLED
				.activate(config);
	}

	private static ComponentTest prepareTest(MeterAlfenScnImpl sut, DummyComponentManager componentManager,
			MyConfig config) throws Exception {
		return prepareTest(sut, componentManager, new DummyTimedata("timedata0"), config);
	}

	private static MyConfig.Builder config() {
		return MyConfig.create() //
				.setId("meter1") //
				.setModbusId("modbus0");
	}

	@Test
	public void testReadScnRegisters() throws Exception {
		final var sut = new MeterAlfenScnImpl();
		final var test = prepareTest(sut, new DummyComponentManager(), config().build());
		final var bridge = (DummyModbusBridge) sut.getBridgeModbus();

		test //
				.next(new TestCase("Run several cycles to let Modbus communication settle"), 20) //
				.next(new TestCase("Currents are scaled from A to mA") //
						.output(ModbusComponent.ChannelId.MODBUS_COMMUNICATION_FAILED, false) //
						.output(MeterAlfenScn.ChannelId.SCN_NAME, "SCN1") //
						.output(MeterAlfenScn.ChannelId.NUMBER_OF_SOCKETS, 2) //
						.output(CURRENT_L1, 16000) //
						.output(CURRENT_L2, 10500) //
						.output(CURRENT_L3, 0) //
						.output(CURRENT, 26500) //
						.output(MeterAlfenScn.ChannelId.ACTUAL_MAX_CURRENT_L1, 32.0f) //
						.output(MeterAlfenScn.ChannelId.MAX_CURRENT_L3, 25.0f) //
						.output(MeterAlfenScn.ChannelId.MAX_CURRENT_VALID_TIME_L2, 300) //
						.output(MeterAlfenScn.ChannelId.SAFE_CURRENT, 6.0f) //
						.output(MeterAlfenScn.ChannelId.MAX_CURRENT_ENABLED, true))

				.next(new TestCase("Unavailable register (NaN) results in null, not 0") //
						.onBeforeProcessImage(() -> bridge.withRegistersFloat32(1409, Float.NaN)))
				.next(new TestCase(), 10) //
				.next(new TestCase() //
						.output(CURRENT_L3, null) //
						.output(ACTIVE_POWER_L3, null) //
						.output(CURRENT, 26500))

				.deactivate();
	}

	@Test
	public void testPowerFromVoltageMeter() throws Exception {
		final var voltageMeter = new DummyElectricityMeter("evseChargePoint0") //
				.withVoltageL1(230000) //
				.withVoltageL2(231000) //
				.withVoltageL3(229000);
		prepareTest(new MeterAlfenScnImpl(), new DummyComponentManager().addComponent(voltageMeter), //
				config().setVoltageMeterId("evseChargePoint0").build()) //
				.next(new TestCase(), 20) //
				.next(new TestCase("Power is voltage of the voltage meter x SCN current") //
						.output(VOLTAGE_L1, 230000) //
						.output(VOLTAGE_L2, 231000) //
						.output(VOLTAGE_L3, 229000) //
						.output(ACTIVE_POWER_L1, 3680) // 230 V x 16 A
						.output(ACTIVE_POWER_L2, 2426) // 231 V x 10.5 A = 2425.5 W
						.output(ACTIVE_POWER_L3, 0) //
						.output(ACTIVE_POWER, 6106) //
						.output(MeterAlfenScn.ChannelId.VOLTAGE_SOURCE_FALLBACK, false)) //
				.deactivate();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "meterUnknown" })
	public void testPowerFromNominalVoltage(String voltageMeterId) throws Exception {
		prepareTest(new MeterAlfenScnImpl(), new DummyComponentManager(), //
				config().setVoltageMeterId(voltageMeterId).build()) //
				.next(new TestCase(), 20) //
				.next(new TestCase("Without a voltage meter the nominal voltage is used") //
						.output(VOLTAGE_L1, 230000) //
						.output(VOLTAGE_L2, 230000) //
						.output(VOLTAGE_L3, 230000) //
						.output(ACTIVE_POWER_L1, 3680) // 230 V x 16 A
						.output(ACTIVE_POWER_L2, 2415) // 230 V x 10.5 A
						.output(ACTIVE_POWER_L3, 0) //
						.output(ACTIVE_POWER, 6095) //
						.output(MeterAlfenScn.ChannelId.VOLTAGE_SOURCE_FALLBACK, true)) //
				.deactivate();
	}

	@Test
	public void testPowerFromPartialVoltages() throws Exception {
		final var voltageMeter = new DummyElectricityMeter("evseChargePoint0") //
				.withVoltageL1(240000);
		prepareTest(new MeterAlfenScnImpl(), new DummyComponentManager().addComponent(voltageMeter), //
				config().setVoltageMeterId("evseChargePoint0").build()) //
				.next(new TestCase(), 20) //
				.next(new TestCase("Missing phase voltages fall back to the nominal voltage") //
						.output(VOLTAGE_L1, 240000) //
						.output(VOLTAGE_L2, 230000) //
						.output(ACTIVE_POWER_L1, 3840) // 240 V x 16 A
						.output(ACTIVE_POWER_L2, 2415) // 230 V x 10.5 A
						.output(ACTIVE_POWER, 6255) //
						.output(MeterAlfenScn.ChannelId.VOLTAGE_SOURCE_FALLBACK, true)) //
				.deactivate();
	}

	@Test
	public void testPhaseRotation() throws Exception {
		prepareTest(new MeterAlfenScnImpl(), new DummyComponentManager(), //
				config().setPhaseRotation(PhaseRotation.L2_L3_L1).build()) //
				.next(new TestCase(), 20) //
				.next(new TestCase("SCN L1 is connected to grid L2, SCN L2 to grid L3, SCN L3 to grid L1") //
						.output(CURRENT_L1, 0) //
						.output(CURRENT_L2, 16000) //
						.output(CURRENT_L3, 10500) //
						.output(ACTIVE_POWER_L2, 3680) //
						.output(ACTIVE_POWER_L3, 2415)) //
				.deactivate();
	}

	@Test
	public void testEnergy() throws Exception {
		final var clock = new TimeLeapClock(Instant.parse("2026-12-20T00:00:00Z"));
		final var timedata = new DummyTimedata("timedata0");
		// Last persisted value, e.g. before a restart of the Edge
		timedata.add(ZonedDateTime.of(2026, 12, 19, 23, 0, 0, 0, ZoneOffset.UTC),
				new ChannelAddress("meter1", "ActiveProductionEnergy"), 1000);
		prepareTest(new MeterAlfenScnImpl(), new DummyComponentManager(clock), timedata, config().build()) //
				.next(new TestCase(), 20) //
				.next(new TestCase("Energy continues from the last persisted value") //
						.output(ACTIVE_POWER, 6095) //
						.output(ACTIVE_PRODUCTION_ENERGY, 1000L) //
						.output(ACTIVE_CONSUMPTION_ENERGY, 0L)) //
				.next(new TestCase("One hour at 6095 W adds 6095 Wh") //
						.timeleap(clock, 1, ChronoUnit.HOURS) //
						.output(ACTIVE_PRODUCTION_ENERGY, 7095L) //
						.output(ACTIVE_CONSUMPTION_ENERGY, 0L)) //
				.deactivate();
	}
}
