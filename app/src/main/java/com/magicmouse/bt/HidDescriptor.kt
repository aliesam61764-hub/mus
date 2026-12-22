package com.magicmouse.bt

/**
 * Combined Bluetooth HID Report Descriptor:
 * - Report ID 1: 3-button Mouse (buttons, X, Y, Wheel) -> 4 bytes payload
 * - Report ID 2: Standard 6KRO Keyboard (modifier, reserved, 6 key codes) -> 8 bytes payload
 */
object HidDescriptor {
    val DESCRIPTOR: ByteArray = byteArrayOf(
        // === MOUSE (Report ID = 1) ===
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
        0x09.toByte(), 0x02.toByte(),       // Usage (Mouse)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), 0x01.toByte(),       //   Report ID (1)
        0x09.toByte(), 0x01.toByte(),       //   Usage (Pointer)
        0xA1.toByte(), 0x00.toByte(),       //   Collection (Physical)
        // 3 buttons
        0x05.toByte(), 0x09.toByte(),       //     Usage Page (Button)
        0x19.toByte(), 0x01.toByte(),       //     Usage Minimum (1)
        0x29.toByte(), 0x03.toByte(),       //     Usage Maximum (3)
        0x15.toByte(), 0x00.toByte(),       //     Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //     Logical Maximum (1)
        0x95.toByte(), 0x03.toByte(),       //     Report Count (3)
        0x75.toByte(), 0x01.toByte(),       //     Report Size (1)
        0x81.toByte(), 0x02.toByte(),       //     Input (Data, Var, Abs)
        // 5-bit padding
        0x95.toByte(), 0x01.toByte(),       //     Report Count (1)
        0x75.toByte(), 0x05.toByte(),       //     Report Size (5)
        0x81.toByte(), 0x03.toByte(),       //     Input (Const, Var, Abs)
        // X, Y, Wheel
        0x05.toByte(), 0x01.toByte(),       //     Usage Page (Generic Desktop)
        0x09.toByte(), 0x30.toByte(),       //     Usage (X)
        0x09.toByte(), 0x31.toByte(),       //     Usage (Y)
        0x09.toByte(), 0x38.toByte(),       //     Usage (Wheel)
        0x15.toByte(), 0x81.toByte(),       //     Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(),       //     Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
        0x95.toByte(), 0x03.toByte(),       //     Report Count (3)
        0x81.toByte(), 0x06.toByte(),       //     Input (Data, Var, Rel)
        0xC0.toByte(),                      //   End Collection
        0xC0.toByte(),                      // End Collection

        // === KEYBOARD (Report ID = 2) ===
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
        0x09.toByte(), 0x06.toByte(),       // Usage (Keyboard)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), 0x02.toByte(),       //   Report ID (2)
        // Modifier keys byte (Ctrl, Shift, Alt, GUI)
        0x05.toByte(), 0x07.toByte(),       //   Usage Page (Keyboard/Keypad)
        0x19.toByte(), 0xE0.toByte(),       //   Usage Minimum (Left Control)
        0x29.toByte(), 0xE7.toByte(),       //   Usage Maximum (Right GUI)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
        0x95.toByte(), 0x08.toByte(),       //   Report Count (8)
        0x81.toByte(), 0x02.toByte(),       //   Input (Data, Var, Abs)
        // Reserved byte
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
        0x81.toByte(), 0x01.toByte(),       //   Input (Const)
        // 6 simultaneous keys (6KRO)
        0x95.toByte(), 0x06.toByte(),       //   Report Count (6)
        0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x65.toByte(),       //   Logical Maximum (101)
        0x05.toByte(), 0x07.toByte(),       //   Usage Page (Keyboard/Keypad)
        0x19.toByte(), 0x00.toByte(),       //   Usage Minimum (0)
        0x29.toByte(), 0x65.toByte(),       //   Usage Maximum (101)
        0x81.toByte(), 0x00.toByte(),       //   Input (Data, Array)
        0xC0.toByte()                       // End Collection
    )

    // Standard USB HID Usage IDs
    val KEY_CODES = mapOf(
        "a" to 0x04, "b" to 0x05, "c" to 0x06, "d" to 0x07, "e" to 0x08,
        "f" to 0x09, "g" to 0x0A, "h" to 0x0B, "i" to 0x0C, "j" to 0x0D,
        "k" to 0x0E, "l" to 0x0F, "m" to 0x10, "n" to 0x11, "o" to 0x12,
        "p" to 0x13, "q" to 0x14, "r" to 0x15, "s" to 0x16, "t" to 0x17,
        "u" to 0x18, "v" to 0x19, "w" to 0x1A, "x" to 0x1B, "y" to 0x1C,
        "z" to 0x1D,
        "1" to 0x1E, "2" to 0x1F, "3" to 0x20, "4" to 0x21, "5" to 0x22,
        "6" to 0x23, "7" to 0x24, "8" to 0x25, "9" to 0x26, "0" to 0x27,
        "enter" to 0x28, "esc" to 0x29, "backspace" to 0x2A, "tab" to 0x2B,
        "space" to 0x2C
    )

    // Modifier bits in Keyboard byte 0
    val MODIFIERS = mapOf(
        "ctrl" to 0x01,
        "shift" to 0x02,
        "alt" to 0x04,
        "gui" to 0x08
    )

    const val REPORT_ID_MOUSE = 1
    const val REPORT_ID_KEYBOARD = 2
}
