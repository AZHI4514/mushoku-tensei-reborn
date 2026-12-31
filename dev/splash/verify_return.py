"""Check the original cast deadlines, including a server removal ahead of client time."""
from pathlib import Path
import re
import sys


def verify(frames, result):
    casts = [int(t) for t in re.findall(r"^burst .*?born=(\d+)", frames, re.M)]
    if len(casts) != 2 or not casts[0] < casts[1] or not result.startswith("PASS capture "):
        raise ValueError("Incomplete original casts or return capture")
    villagers, player = (born + 480 for born in casts)
    values = dict(pair.split("=") for pair in result.strip().split()[2:])
    if not casts[1] < int(values["tracked"]) < villagers:
        raise ValueError("Missing three tracked villagers with the original film")
    if values["bursts"] != "0" or values["frozen"] != "false" or values["rebound"] != "false":
        raise ValueError("Replayed burst, stale bind or reappearing film")
    if (int(values["serverWet"]), int(values["serverDry"])) != (player - 1, player):
        raise ValueError(f"Server film must end on original tick {player}")
    last, dry, server = (int(values[k]) for k in ("clientWet", "clientDry", "serverAtDry"))
    if not casts[1] < last < player or dry == 0 or server == 0:
        raise ValueError("Missing client transition or film persisted beyond deadline")
    # A removal packet may arrive while the local clock still reads the previous tick.
    if max(dry, server) < player:
        raise ValueError("Client film vanished before expiry on both clocks")
    return f"PASS original expiry {player}, first dry client tick {dry} at server tick {server}, no replay"


if __name__ == "__main__":
    run = Path(sys.argv[1])
    print(verify((run / "frames.txt").read_text("utf-8"), (run / "result.txt").read_text("utf-8")))
