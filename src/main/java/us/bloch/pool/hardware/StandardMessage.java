/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import java.util.Arrays;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.CP;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.PP;

/**
 * A standard Pentair RS-485 bus message (framed with {@code 0x00 0xFF 0xA5} and a two-byte
 * checksum). Used by pool controllers (SunTouch, EasyTouch, IntelliTouch), IntelliFlo pumps,
 * QuickTouch/ScreenLogic remotes, and most other Pentair peripherals. Instances are obtained with
 * the static factory {@link #newInstance}.
 */
public non-sealed class StandardMessage extends Message {
    /**
     * The four-byte header generated when sending standard messages to the bus. Note that this
     * has an additional leading {@code 0xff} byte compared to the three-byte receive header; some
     * devices (such as the IntelliFlo pump) require this leading {@code 0xff} to receive messages.
     * Per Postel's principle, we accept the minimal three-byte header on receive, but generate the
     * full four-byte header on send.
     */
    private static final byte[] SEND_HEADER = { (byte) 0xff, 0x00, (byte) 0xff, (byte) 0xa5 };

    /** The protocol of this message (0x01 for common controller protocol; 0x00 for pumps and some peripherals). */
    public final byte proto;

    /** The source ID of this message. */
    public final byte src;

    /**
     * Creates a standard Pentair message with the specified contents. Note that the data array is
     * included in the message directly; it is not copied.
     *
     * @param proto the protocol of this message
     * @param dst the destination ID of this message
     * @param src the source ID of this message
     * @param cmd the command code of this message
     * @param data the data of this message
     * @throws NullPointerException if data is null
     * @throws IllegalArgumentException if data is longer than 255 bytes
     */
    StandardMessage(byte proto, byte dst, byte src, byte cmd, byte[] data) {
        super(dst, cmd, data);
        if (data.length > 0xff)
            throw new IllegalArgumentException("Data too long (" + data.length + " bytes)");

        this.proto = proto;
        this.src = src;
    }

    /**
     * Creates a standard Pentair message with the specified contents. Note that the data array is
     * included in the message directly; it is not copied. Different values of ver and cmd will
     * yield instances of different subclasses of {@code StandardMessage}, as dictated by the cmd
     * and (rarely) dst parameters.
     *
     * @param ver the protocol of this message
     * @param dst the destination ID of this message
     * @param src the source ID of this message
     * @param cmd the command code of this message
     * @param data the data of this message
     * @return a message with the specified contents
     * @throws NullPointerException if data is null
     * @throws IllegalArgumentException if data is longer than 255 bytes
     */
    public static StandardMessage newInstance(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        if (ver == CP) {
            switch (cmd) {
                case SYS: return new SystemStatus(ver, dst, src, cmd, data);
                case CLS: return new ClockStatus(ver, dst, src, cmd, data);
                case CLQ: return new ClockStatusQuery(ver, dst, src, cmd, data);
                case CLC: return new ClockChangeRequest(ver, dst, src, cmd, data);
                case HTQ: return new HeatStatusQuery(ver, dst, src, cmd, data);
                case HTS: return new HeatStatus(ver, dst, src, cmd, data);
                case RLQ: return new Remote.LayoutQuery(ver, dst, src, cmd, data);
                case RLS: return new Remote.LayoutStatus(ver, dst, src, cmd, data);
                case RLC: return new Remote.LayoutChangeRequest(ver, dst, src, cmd, data);
                case DLC: return new CancelDelayRequest(ver, dst, src, cmd, data);
                case CSC: return new CircuitStateChangeRequest(ver, dst, src, cmd, data);
                case HTC: return new HeatConfigurationChangeRequest(ver, dst, src, cmd, data);
                case CCS: return new Chlorinator.Status(ver, dst, src, cmd, data);
                case CCQ: return new Chlorinator.StatusQuery(ver, dst, src, cmd, data);
                case CCC: return new Chlorinator.ConfigurationChangeRequest(ver, dst, src, cmd, data);
                case FVQ: return new FirmwareVersionQuery(ver, dst, src, cmd, data);
                case FVS: return new FirmwareVersionStatus(ver, dst, src, cmd, data);
                case SCR: return new StateChangeResponse(ver, dst, src, cmd, data);
            }
        } else if (ver == PP) {
            switch (cmd) {
                case PRM: return new Pump.SpeedMessage(ver, dst, src, cmd, data);
                case PCM: return new Pump.ControlRegimenMessage(ver, dst, src, cmd, data);
                case PPM: return new Pump.PowerStateMessage(ver, dst, src, cmd, data);
                case PSM: return PentairBusCodes.Station.isPump(dst)
                        ? new Pump.StatusRequest(ver, dst, src, cmd, data)
                        : new Pump.Status(ver, dst, src, cmd, data);
                case ICQ:
                    if (PentairBusCodes.Station.isChemController(dst))
                        return new IntelliChemStatusQuery(ver, dst, src, cmd, data);
                    break;
            }
        }

        // If we don't recognize the message type, just return an "untyped" StandardMessage
        return new StandardMessage(ver, dst, src, cmd, data);
    }

    @Override boolean matchesResponse(Message response) {
        if (response instanceof StateChangeResponse ack)
            return ack.acknowledgedCommand == cmd;
        if (proto == PP && response instanceof StandardMessage sm)
            return PentairBusCodes.Station.isPump(dst) && sm.src == dst && sm.dst == src;
        return true;
    }

    @Override byte[] toWireBytes() {
        byte[] rawMsg = new byte[SEND_HEADER.length + 5 + data.length + 2];
        System.arraycopy(SEND_HEADER, 0, rawMsg, 0, SEND_HEADER.length);
        int cursor = SEND_HEADER.length;
        rawMsg[cursor++] = proto;
        rawMsg[cursor++] = dst;
        rawMsg[cursor++] = src;
        rawMsg[cursor++] = cmd;
        rawMsg[cursor++] = (byte) data.length;
        System.arraycopy(data, 0, rawMsg, cursor, data.length);
        cursor += data.length;

        int checksum = 0;
        for (int i = SEND_HEADER.length - 1; i < cursor; ++i)
            checksum += PentairBus.toInt(rawMsg[i]);
        rawMsg[cursor++] = (byte) (checksum >> 8);
        rawMsg[cursor++] = (byte) checksum;

        assert cursor == rawMsg.length;
        return rawMsg;
    }

    /**
     * Returns a string representation for this message, including all of the underlying data.
     * Subclasses override this method with one that interprets the data as appropriate.
     */
    @Override public String toString() {
        return String.format("Ver: %02x, Dst: %02x, Src: %02x, Cmd: %02x, Data: %s",
                proto, dst, src, cmd, PentairBus.toHexString(data));
    }

    /** Two standard messages are equal if they contain the same bytes (proto, dst, src, cmd, and data). */
    @Override public final boolean equals(Object o) {
        return (o instanceof StandardMessage msg) && proto == msg.proto && dst == msg.dst
                && src == msg.src && cmd == msg.cmd && Arrays.equals(data, msg.data);
    }

    /** Returns a hash code for this message (a digest of the underlying bytes). */
    @Override public final int hashCode() {
        int header = (proto & 0xff) | ((dst & 0xff) << 8)
                | ((src & 0xff) << 16) | ((cmd & 0xff) << 24);
        return 31 * header + Arrays.hashCode(data);
    }
}
