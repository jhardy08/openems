package io.openems.edge.evse.chargepoint.alfen.scn;

import io.openems.common.test.AbstractComponentConfig;
import io.openems.common.types.MeterType;
import io.openems.edge.meter.api.PhaseRotation;

@SuppressWarnings("all")
public class MyConfig extends AbstractComponentConfig implements Config {

	protected static class Builder {
		private String id;
		private MeterType type = MeterType.CONSUMPTION_METERED;
		private String modbusId;
		private int modbusUnitId = 200;
		private PhaseRotation phaseRotation = PhaseRotation.L1_L2_L3;
		private String voltageMeterId = "";
		private int nominalVoltage = 230;

		private Builder() {
		}

		public Builder setId(String id) {
			this.id = id;
			return this;
		}

		public Builder setType(MeterType type) {
			this.type = type;
			return this;
		}

		public Builder setModbusId(String modbusId) {
			this.modbusId = modbusId;
			return this;
		}

		public Builder setModbusUnitId(int modbusUnitId) {
			this.modbusUnitId = modbusUnitId;
			return this;
		}

		public Builder setPhaseRotation(PhaseRotation phaseRotation) {
			this.phaseRotation = phaseRotation;
			return this;
		}

		public Builder setVoltageMeterId(String voltageMeterId) {
			this.voltageMeterId = voltageMeterId;
			return this;
		}

		public Builder setNominalVoltage(int nominalVoltage) {
			this.nominalVoltage = nominalVoltage;
			return this;
		}

		public MyConfig build() {
			return new MyConfig(this);
		}
	}

	/**
	 * Create a Config builder.
	 *
	 * @return a {@link Builder}
	 */
	public static Builder create() {
		return new Builder();
	}

	private final Builder builder;

	private MyConfig(Builder builder) {
		super(Config.class, builder.id);
		this.builder = builder;
	}

	@Override
	public MeterType type() {
		return this.builder.type;
	}

	@Override
	public String modbus_id() {
		return this.builder.modbusId;
	}

	@Override
	public int modbusUnitId() {
		return this.builder.modbusUnitId;
	}

	@Override
	public PhaseRotation phaseRotation() {
		return this.builder.phaseRotation;
	}

	@Override
	public String voltageMeter_id() {
		return this.builder.voltageMeterId;
	}

	@Override
	public int nominalVoltage() {
		return this.builder.nominalVoltage;
	}
}
