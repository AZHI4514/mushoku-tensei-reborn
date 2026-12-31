"""Run with python -B dev/splash/test_return.py, without launching Minecraft."""
import unittest

from verify_return import verify


FRAMES = "burst 233 SplashBurst[born=295]\nburst 299 SplashBurst[born=360]\n"
CAPTURE = ("PASS capture tracked=524 serverWet=839 serverDry=840 clientWet=838 "
           "clientDry=839 serverAtDry=840 bursts=0 frozen=false rebound=false")


class ExpiryTest(unittest.TestCase):
    def test_server_removal_can_arrive_before_client_clock_catches_up(self):
        self.assertIn("PASS", verify(FRAMES, CAPTURE))

    def test_client_clock_can_reach_deadline_first(self):
        trace = CAPTURE.replace("clientDry=839 serverAtDry=840", "clientDry=840 serverAtDry=839")
        self.assertIn("PASS", verify(FRAMES, trace))

    def test_reject_wrong_deadline_or_playback(self):
        for field, wrong in (("serverWet=839", "serverWet=838"), ("serverDry=840", "serverDry=841"),
                             ("serverAtDry=840", "serverAtDry=839"), ("bursts=0", "bursts=1"),
                             ("tracked=524", "tracked=0"), ("clientWet=838", "clientWet=840"),
                             ("frozen=false", "frozen=true"), ("rebound=false", "rebound=true")):
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify(FRAMES, CAPTURE.replace(field, wrong))

    def test_expected_expiry_comes_from_original_cast(self):
        with self.assertRaisesRegex(ValueError, "841"):
            verify(FRAMES.replace("born=360", "born=361"), CAPTURE)


if __name__ == "__main__":
    unittest.main()
