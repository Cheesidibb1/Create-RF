package com.createrf.compat.cc;

import com.createrf.registry.ModRegistry;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * CC: Tweaked integration. This package is only ever loaded when CC: Tweaked is present
 * (see {@code CreateRF#registerCaps}); nothing outside it references CC classes.
 */
public final class CCCompat {
    private CCCompat() {}

    public static void init() {
        // nothing to do at setup time; peripherals are exposed through capabilities
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(PeripheralCapability.get(), ModRegistry.RADIO_BE.get(), (be, side) -> new RadioPeripheral(be));
    }
}
