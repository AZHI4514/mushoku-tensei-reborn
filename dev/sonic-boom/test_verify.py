"""Exercise frame selection without a client, using the real image decoder and ring scorer."""
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from PIL import Image, ImageDraw

from verify import flight


class FlightFrames(unittest.TestCase):
    def setUp(self):
        directory = TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)

    def capture(self, index, tick, distance, arc, label="flight", view="FIRST_PERSON"):
        image = Image.new("RGB", (960, 540))
        image.putpixel((0, 0), (index, 0, 0))  # Identify the returned HUD frame.
        ImageDraw.Draw(image).arc((310, 100, 650, 440), 0, arc, fill="white", width=30)
        image.save(self.root / f"front-{index}.png")
        with (self.root / "samples.txt").open("a", encoding="utf8") as log:
            log.write(f"{index} {tick} -1.0 {view} distance={distance} stop=-1 {label}\n")

    def test_far_ring_cannot_complete_a_partial_near_frame(self):
        self.capture(1, 286, 4, 225)
        self.capture(2, 288, 8, 360, "null")
        image, coverage = flight(self.root)
        self.assertEqual(1, image[0, 0, 0])
        self.assertIn(coverage, (20, 21), "8-block ring credited to the 4-block frame")

    def test_best_valid_frame_supplies_both_pixels_and_score(self):
        self.capture(1, 286, 4, 180)
        self.capture(2, 287, 6, 225)
        self.capture(3, 287, 6, 360)
        image, coverage = flight(self.root)
        self.assertEqual((3, 32), (image[0, 0, 0], coverage))

    def test_invalid_samples_do_not_substitute_for_a_missing_flight(self):
        self.capture(1, 286, 4, 360, view="THIRD_PERSON_BACK")
        self.capture(2, 286, 4, 360, "impact")
        self.capture(3, 315, 6, 360)
        self.capture(4, 286, 8, 360)
        with self.assertRaisesRegex(AssertionError, "Missing 4"):
            flight(self.root)


if __name__ == "__main__":
    unittest.main()
