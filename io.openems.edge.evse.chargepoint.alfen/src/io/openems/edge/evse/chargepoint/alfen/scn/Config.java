package io.openems.edge.evse.chargepoint.alfen.scn;

import org.osgi.service.metatype.annotations.AttributeDefinition;
import org.osgi.service.metatype.annotations.ObjectClassDefinition;

import io.openems.common.types.MeterType;
import io.openems.edge.meter.api.PhaseRotation;

@ObjectClassDefinition(//
		name = "Meter Alfen Smart Charging Network (SCN)", //
		description = "Total consumption of an Alfen Smart Charging Network. "
				+ "The SCN registers provide currents only; power is calculated with the voltages of another meter.")
@interface Config {

	@AttributeDefinition(name = "Component-ID", description = "Unique ID of this Component")
	String id() default "meter0";

	@AttributeDefinition(name = "Alias", description = "Human-readable name of this Component; defaults to Component-ID")
	String alias() default "";

	@AttributeDefinition(name = "Is enabled?", description = "Is this Component enabled?")
	boolean enabled() default true;

	@AttributeDefinition(name = "Meter-Type", description = "What is measured by this Meter?")
	MeterType type() default MeterType.CONSUMPTION_METERED;

	@AttributeDefinition(name = "Modbus-ID", description = "ID of Modbus bridge.")
	String modbus_id() default "modbus0";

	@AttributeDefinition(name = "Modbus Unit-ID", description = "The Unit-ID of the Alfen station (SCN registers).")
	int modbusUnitId() default 200;

	@AttributeDefinition(name = "Phase Rotation", description = "Apply standard or rotated wiring")
	PhaseRotation phaseRotation() default PhaseRotation.L1_L2_L3;

	@AttributeDefinition(name = "Voltage Meter-ID", description = "ID of the meter that provides the phase voltages, "
			+ "e.g. the Alfen charge point. If empty or unavailable, the nominal voltage is used.", required = false)
	String voltageMeter_id() default "";

	@AttributeDefinition(name = "Nominal Voltage [V]", description = "Phase voltage used if no measured voltage is available")
	int nominalVoltage() default 230;

	String webconsole_configurationFactory_nameHint() default "Meter Alfen SCN [{id}]";

}
