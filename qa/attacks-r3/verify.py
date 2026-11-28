"""Verify the chosen server clips against the animation and moving bones on each real client."""
from pathlib import Path
import argparse

def verify(folder: Path) -> None:
    if (folder / "editor-ui").read_text(encoding="utf-8").strip() != "PASS":
        raise AssertionError("The attack list editor did not complete its six-clip edit")
    server = (folder / "server.tsv").read_text(encoding="utf-8").splitlines()
    if not server or server[-1] != "PASS":
        raise ValueError("The server did not finish the attack sequence")
    records = [line.split("\t") for line in server if line[:1].isdigit()]
    if len(records) != 19 or len({row[0] for row in records}) != 19:
        raise ValueError("Expected seven Auto, six manual, two conditional, two random and two weighted attacks")
    if [row[1] for row in records] != ["1"]*7 + ["2"]*6 + ["3"]*2 + ["4"]*2 + ["5"]*2:
        raise ValueError("The server missed a selection mode")
    for participant in ("editor", "observer"):
        poses = {}
        for line in (folder / (participant + ".tsv")).read_text(encoding="utf-8").splitlines():
            serial, clip, controller, bone = line.split("\t")
            poses[serial] = (clip, controller, bone)
        for serial, _, clip, _, _ in records:
            if serial not in poses or poses[serial][0] != clip or not poses[serial][2]:
                raise AssertionError(f"{participant} did not render moving bones for attack {serial}: {clip}")
        controllers = {value[1] for value in poses.values()}
        if "yblk_state" not in controllers or len(controllers) < 2:
            raise AssertionError(f"{participant} did not demonstrate both mapped and registered source playback")
    print("Two clients rendered the server-selected clip and moving bones on all 19 attacks.")

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("results", type=Path)
    verify(parser.parse_args().results)
