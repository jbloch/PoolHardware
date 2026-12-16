/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

/**
 * Low-level interface to the Pentair RS-485 pool automation bus.
 *
 * <p>The primary entry point is {@link us.bloch.pool.hardware.PentairBus}, which monitors a serial
 * port connected to an RS-485 transceiver, parses incoming wire frames into strongly typed
 * {@link us.bloch.pool.hardware.Message} instances, delivers them to subscribers, and supports
 * request/response interactions via {@link us.bloch.pool.hardware.PentairBus#rpc(Message)}.
 *
 * <p>Both bus framing formats are supported: {@link us.bloch.pool.hardware.StandardMessage} (used
 * by Pentair controllers such as SunTouch/EasyTouch/IntelliTouch, IntelliFlo pumps, and
 * QuickTouch/ScreenLogic remotes) and {@link us.bloch.pool.hardware.Chlorinator.Message} (used for
 * direct controller-to-cell traffic with IntelliChlor/iChlor salt chlorine generators).
 */
package us.bloch.pool.hardware;
