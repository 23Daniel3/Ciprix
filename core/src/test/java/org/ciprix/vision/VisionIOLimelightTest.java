package org.ciprix.vision;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.wpi.first.networktables.NetworkTable;
import edu.wpi.first.networktables.NetworkTableInstance;
import org.junit.jupiter.api.Test;

class VisionIOLimelightTest {

  /** x, y, z, roll, pitch, yaw, latency, tag count, span, distance, area. */
  private static final double[] BOTPOSE = {3, 4, 0, 0, 0, 0, 20, 1, 0, 2, 1};

  @Test
  void readsEveryImageSinceTheLastCycleAndTheHeartbeat() {
    NetworkTable table = NetworkTableInstance.getDefault().getTable("limelight-test");
    VisionIOLimelight io = new VisionIOLimelight("limelight-test", null);
    VisionIO.VisionIOInputs inputs = new VisionIO.VisionIOInputs();
    io.updateInputs(inputs);
    assertFalse(inputs.poseObservations.length > 0);

    try (var botpose = table.getDoubleArrayTopic("botpose_wpiblue").publish();
        var heartbeat = table.getIntegerTopic("hb").publish()) {
      heartbeat.set(1);
      // Three images between two cycles (different values: an equal one is not sent again).
      for (int image = 0; image < 3; image++) {
        double[] pose = BOTPOSE.clone();
        pose[0] += 0.1 * image;
        botpose.set(pose);
      }
      io.updateInputs(inputs);

      assertEquals(3, inputs.poseObservations.length);
      assertTrue(inputs.connected);
    }
  }
}
