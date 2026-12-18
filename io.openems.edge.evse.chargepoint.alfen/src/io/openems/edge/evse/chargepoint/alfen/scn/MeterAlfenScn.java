package io.openems.edge.evse.chargepoint.alfen.scn;

import static io.openems.common.types.OpenemsType.BOOLEAN;
import static io.openems.common.types.OpenemsType.FLOAT;
import static io.openems.common.types.OpenemsType.INTEGER;
import static io.openems.common.types.OpenemsType.STRING;

import io.openems.common.channel.Level;
import io.openems.common.channel.PersistencePriority;
import io.openems.common.channel.Unit;
import io.openems.edge.common.channel.Doc;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.meter.api.ElectricityMeter;

/**
 * Total consumption of an Alfen Smart Charging Network (SCN), read from the
 * station-level SCN registers (Modbus Unit-ID 200).
 *
 * <p>
 * The SCN registers provide the per-phase currents only. Voltages and active
 * power are calculated from the voltages of another {@link ElectricityMeter} or
 * from a nominal voltage.
 */
public interface MeterAlfenScn extends ElectricityMeter, OpenemsComponent {

	public enum ChannelId implements io.openems.edge.common.channel.ChannelId {
		SCN_NAME(Doc.of(STRING)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN name")), //
		NUMBER_OF_SOCKETS(Doc.of(INTEGER)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("Number of sockets in the SCN")), //
		ACTUAL_MAX_CURRENT_L1(Doc.of(FLOAT)//
				.unit(Unit.AMPERE)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN actual max current L1")), //
		ACTUAL_MAX_CURRENT_L2(Doc.of(FLOAT)//
				.unit(Unit.AMPERE)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN actual max current L2")), //
		ACTUAL_MAX_CURRENT_L3(Doc.of(FLOAT)//
				.unit(Unit.AMPERE)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN actual max current L3")), //
		MAX_CURRENT_L1(Doc.of(FLOAT)//
				.unit(Unit.AMPERE)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN Modbus slave max current L1")), //
		MAX_CURRENT_L2(Doc.of(FLOAT)//
				.unit(Unit.AMPERE)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN Modbus slave max current L2")), //
		MAX_CURRENT_L3(Doc.of(FLOAT)//
				.unit(Unit.AMPERE)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN Modbus slave max current L3")), //
		MAX_CURRENT_VALID_TIME_L1(Doc.of(INTEGER)//
				.unit(Unit.SECONDS)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("Remaining valid time of the max current L1")), //
		MAX_CURRENT_VALID_TIME_L2(Doc.of(INTEGER)//
				.unit(Unit.SECONDS)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("Remaining valid time of the max current L2")), //
		MAX_CURRENT_VALID_TIME_L3(Doc.of(INTEGER)//
				.unit(Unit.SECONDS)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("Remaining valid time of the max current L3")), //
		SAFE_CURRENT(Doc.of(FLOAT)//
				.unit(Unit.AMPERE)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN safe current")), //
		MAX_CURRENT_ENABLED(Doc.of(BOOLEAN)//
				.persistencePriority(PersistencePriority.LOW)//
				.text("SCN Modbus slave max current enabled")), //
		VOLTAGE_SOURCE_FALLBACK(Doc.of(Level.INFO)//
				.text("No measured voltage available; power is calculated with the nominal voltage")), //
		;

		private final Doc doc;

		private ChannelId(Doc doc) {
			this.doc = doc;
		}

		@Override
		public Doc doc() {
			return this.doc;
		}
	}
}
