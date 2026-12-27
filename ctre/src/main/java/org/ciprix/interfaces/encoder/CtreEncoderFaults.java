package org.ciprix.interfaces.encoder;

import com.ctre.phoenix6.hardware.CANcoder;
import java.util.ArrayList;
import java.util.List;

/** Utility class to generate fault strings for CTRE Phoenix 6 encoders. */
public final class CtreEncoderFaults {
  private static final String[] NO_FAULTS = new String[0];

  private CtreEncoderFaults() {}

  /** Checks for faults in a CTRE CANcoder (Phoenix 6). */
  public static String[] getCANcoderFaults(CANcoder encoder) {
    // A healthy encoder, read every cycle, allocates no list.
    List<String> faults = null;

    if (Boolean.TRUE.equals(encoder.getFault_Hardware().getValue())) {
      faults = add(faults, "Fault: Hardware Failure");
    }
    if (Boolean.TRUE.equals(encoder.getFault_BootDuringEnable().getValue())) {
      faults = add(faults, "Fault: Boot During Enable");
    }
    if (Boolean.TRUE.equals(encoder.getFault_Undervoltage().getValue())) {
      faults = add(faults, "Fault: Undervoltage");
    }
    if (Boolean.TRUE.equals(encoder.getFault_BadMagnet().getValue())) {
      faults = add(faults, "CRITICAL: Bad Magnet / Out of Range");
    }
    if (Boolean.TRUE.equals(encoder.getFault_UnlicensedFeatureInUse().getValue())) {
      faults = add(faults, "Fault: Unlicensed Feature In Use");
    }
    if (!encoder.getPosition().getStatus().isOK()) {
      faults = add(faults, "CRITICAL: CAN DISCONNECTED");
    }

    return faults == null ? NO_FAULTS : faults.toArray(NO_FAULTS);
  }

  private static List<String> add(List<String> faults, String fault) {
    List<String> list = faults == null ? new ArrayList<>() : faults;
    list.add(fault);
    return list;
  }
}
