package io.openems.edge.evse.chargepoint.alfen;

import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.chain;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverters.SCALE_FACTOR_3;

import io.openems.edge.bridge.modbus.api.ElementToChannelConverter;

/**
 * {@link ElementToChannelConverter}s shared by the Alfen components.
 */
public final class AlfenConverters {

	/**
	 * Chargers with a Reallin power meter (produced after 2021) report NaN for
	 * unavailable registers (see Alfen "Modbus for ACE" Appendix E). Without this
	 * converter the NaN would silently end up as '0' in the Channel.
	 */
	public static final ElementToChannelConverter IGNORE_NAN = new ElementToChannelConverter(//
			value -> switch (value) {
			case Float f -> f.isNaN() ? null : f;
			case Double d -> d.isNaN() ? null : d;
			case null, default -> value;
			}, //
			value -> value);

	/**
	 * Ignores NaN like {@link #IGNORE_NAN}, then converts [A] to [mA], [V] to [mV]
	 * or [Hz] to [mHz].
	 */
	public static final ElementToChannelConverter IGNORE_NAN_AND_SCALE_FACTOR_3 = chain(IGNORE_NAN, SCALE_FACTOR_3);

	private AlfenConverters() {
	}
}
