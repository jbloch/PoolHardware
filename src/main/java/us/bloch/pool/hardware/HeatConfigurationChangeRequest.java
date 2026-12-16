/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Protocol.*;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;
import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;

/** A request to change the seek temperature and heat source for the pool and spa. */
public class HeatConfigurationChangeRequest extends StandardMessage
        implements RequestMessage<StateChangeResponse> {
    /** Pool seek temperature (also known as "setpoint"). */
    public final int poolSeekTemp;

    /** Spa seek temperature (also known as "setpoint"). */
    public final int spaSeekTemp;

    /** Pool heat source. */
    public final PentairBus.HeatSource poolHeatSource;

    /** Spa heat source. */
    public final PentairBus.HeatSource spaHeatSource;

    HeatConfigurationChangeRequest(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == HTC;

        poolSeekTemp = PentairBus.toInt(data[0]);
        spaSeekTemp = PentairBus.toInt(data[1]);
        poolHeatSource = PentairBus.HeatSource.poolSourceFromCode(data[2]);
        spaHeatSource = PentairBus.HeatSource.spaSourceFromCode(data[2]);
    }

    /**
     * Returns a heat configuration change request message to reconfigure the heating system as
     * specified.
     *
     * @param poolSeekTemp the desired pool seek temperature (AKA setpoint), in {@code [0, 127]}
     * @param spaSeekTemp the desired spa seek temperature (AKA setpoint), in {@code [0, 127]}
     * @param poolSource the desired pool heat source
     * @param spaSource the desired spa heat source
     * @throws NullPointerException if {@code poolSource} or {@code spaSource} is null
     * @throws IllegalArgumentException if either seek temperature is less than 0 or greater than 127
     */
    public HeatConfigurationChangeRequest(int poolSeekTemp, int spaSeekTemp,
            PentairBus.HeatSource poolSource, PentairBus.HeatSource spaSource) {
        this(CP, CTL, RSL, HTC, new byte[]{(byte) poolSeekTemp, (byte) spaSeekTemp,
                PentairBus.HeatSource.codeFromSources(poolSource, spaSource), 0x00});

        if (poolSeekTemp < 0 || poolSeekTemp > 127 || spaSeekTemp < 0 || spaSeekTemp > 127)
            throw new IllegalArgumentException(
                    "Seek temperature(s) out of range: " + poolSeekTemp + ", " + spaSeekTemp);
    }

    @Override public Class<StateChangeResponse> responseType() {
        return StateChangeResponse.class;
    }

    /** Returns a string representation of this message. */
    public String toString() {
        return String.format("Heat configuration change request: Pool seek temp: %d°, "
                + "Spa seek temp: %d°, Pool heat source: %s, Spa heat source: %s",
                poolSeekTemp, spaSeekTemp, poolHeatSource, spaHeatSource);
    }
}
