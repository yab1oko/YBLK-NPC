"""Evaluate the displayed torso, true displacement and safety on each simulation independently."""

import csv, json, math, statistics, sys
from collections import defaultdict
from pathlib import Path

folder = Path(sys.argv[1])


def read(file):
    with file.open(encoding="utf-8") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def wrap(a):
    return (a + 180) % 360 - 180


def pose(rows, r):
    x, z, tx, tz, y, b = map(
        float, [r["x"], r["z"], r["endX"], r["endZ"], r["y"], r["bearing"]]
    )
    dx, dz = tx - x, tz - z
    length = math.hypot(dx, dz)
    headings = []
    velocity = []
    laterals = []
    steps = []
    indices = []
    body_steps = []
    heads = []
    spins = 0
    accum = 0.0
    backward = 0.0
    prev = None
    best = float("inf")
    minY = y
    fire = 0
    collision = 0
    moves = 0
    active = False
    max_builds = 0
    previous_progress = 0
    entered_wall = False
    px = x
    pz = z
    for row in rows:
        xx, zz, yy, angle, head = map(
            float, [row["x"], row["z"], row["y"], row["body"], row["head"]]
        )
        step = math.hypot(xx - px, zz - pz)
        progress = ((xx - x) * dx + (zz - z) * dz) / length
        distance = math.hypot(xx - tx, zz - tz)
        best = min(best, distance)
        active = active or row["active"] == "true" or step > 0.004
        if active:
            lateral = abs((xx - x) * dz - (zz - z) * dx) / length
            laterals.append(lateral)
            minY = min(minY, yy)
            fire += row["fire"] == "true"
            collision += row["collision"] == "true"
            max_builds = max(max_builds, int(row["builds"]))
            if prev is not None:
                turn = wrap(angle - prev)
                body_steps.append(abs(turn))
                if abs(turn) > 90:
                    spins += 1
                    accum = 0
                elif abs(turn) > 0.001:
                    accum = accum + turn if turn * accum >= 0 else turn
                    if abs(accum) >= 359.9:
                        spins += 1
                        accum = 0
            if (
                r["actor"] in ("wall", "dynamic_wall")
                and 16.5 - 0.29 < xx - x < 19.5 + 0.29
                and abs(zz - z) < 2.5 + 0.29
            ):
                entered_wall = True
            if step > 0.004:
                moves += 1
                headings.append(abs(wrap(angle - b)))
                velocity.append(
                    abs(wrap(math.degrees(math.atan2(px - xx, zz - pz)) - b))
                )
                steps.append(step)
                heads.append(abs(wrap(head - angle)))
                backward += max(0, previous_progress - progress)
            if int(row["node"]) >= 0 and (
                not indices or indices[-1] != int(row["node"])
            ):
                indices.append(int(row["node"]))
        px, pz, prev, previous_progress = xx, zz, angle, progress
        if active and distance <= 0.8:
            break
    return {
        "meters": round(length, 4),
        "ticks_moving": moves,
        "nearest": round(best, 3),
        "reached": best <= 0.8,
        "body_mean_deg": round(statistics.mean(headings), 3) if headings else None,
        "body_max_deg": round(max(headings, default=0), 3),
        "within_15_pct": round(100 * sum(h <= 15 for h in headings) / max(1, moves), 2),
        "max_lateral_blocks": round(max(laterals, default=0), 4),
        "spins": spins,
        "max_body_step_deg": round(max(body_steps, default=0), 3),
        "velocity_mean_deg": round(statistics.mean(velocity), 3) if velocity else None,
        "velocity_max_deg": round(max(velocity, default=0), 3),
        "max_head_body_deg": round(max(heads, default=0), 3),
        "max_backtrack_blocks": round(backward, 3),
        "min_y_from_floor": round(minY - y, 3),
        "in_fire_ticks": fire,
        "in_wall": entered_wall,
        "collision_ticks": collision,
        "max_speed": round(max(steps, default=0), 4),
        "searches_max_20": max_builds,
        "node_indices": indices,
    }


routes = {r["actor"]: r for r in read(folder / "routes.tsv")}
all_data = {}
checks = {}
for file in [folder / "server.tsv", *sorted(folder.glob("client-*.tsv"))]:
    groups = defaultdict(list)
    for row in read(file):
        groups[row["actor"]].append(row)
    all_data[file.stem] = {}
    for name, route in routes.items():
        m = pose(groups[name], route)
        all_data[file.stem][name] = m
        checks[file.stem + "/" + name + "/arrival"] = m["reached"]
        if name.startswith(("axis", "slope")):
            checks[file.stem + "/" + name + "/headings"] = (
                m["body_mean_deg"] is not None
                and m["body_mean_deg"] <= 8
                and m["within_15_pct"] >= 90
                and m["spins"] == 0
                and m["max_lateral_blocks"] <= 0.75
            )
        elif name in ("turn_walk", "wrap_run"):
            checks[file.stem + "/" + name + "/bounded_turn"] = (
                m["spins"] == 0 and m["max_body_step_deg"] <= 32
            )
        else:
            checks[file.stem + "/" + name + "/traversal"] = (
                not m["in_wall"]
                and m["in_fire_ticks"] == 0
                and m["min_y_from_floor"] >= -0.15
            )
            if name == "door":
                checks[file.stem + "/door/no_spin"] = m["spins"] == 0
        if file.stem.startswith("client"):
            checks[file.stem + "/server_only"] = not any(
                rr["active"] == "true" for g in groups.values() for rr in g
            )
checks["physical_clients"] = len(all_data) == (
    3 if "players=2" in (folder / "ready-server").read_text() else 2
)
checks["door_opened"] = (folder / "door.txt").is_file()
if "dynamic_wall" in routes:
    changes = (
        (folder / "dynamic.txt").read_text()
        if (folder / "dynamic.txt").is_file()
        else ""
    )
    checks["live_obstacles_inserted"] = "wall " in changes and "gap " in changes
checks["complete"] = (folder / "complete").exists() and not (folder / "failed").exists()
for device, group in all_data.items():
    for name, m in group.items():
        print(
            device,
            name,
            "mean",
            m["body_mean_deg"],
            "max",
            m["body_max_deg"],
            "lateral",
            m["max_lateral_blocks"],
            "spin",
            m["spins"],
            "within15",
            m["within_15_pct"],
            "reached",
            m["reached"],
        )
out = {"checks": checks, "surfaces": all_data}
(folder / "analysis.json").write_text(json.dumps(out, indent=2), encoding="utf8")
for k, v in checks.items():
    if not v:
        print("FAIL", k)
sys.exit(0 if all(checks.values()) else 2)
