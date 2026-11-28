"""Summarize independently sampled entity positions and actual Pathfinder callback counts."""

import csv, json, math, re, statistics, sys
from collections import Counter, defaultdict
from pathlib import Path

folder = Path(sys.argv[1])
mode = (
    (folder / "mode").read_text().strip()
    if (folder / "mode").exists()
    else (
        "baseline"
        if folder.name.startswith("baseline")
        else "enabled"
        if any(folder.glob("hud-*.txt"))
        else "disabled"
    )
)


def table(path):
    with path.open() as f:
        return list(csv.DictReader(f, delimiter="\t"))


def diffangle(a, b):
    return abs((a - b + 180) % 360 - 180)


data = defaultdict(list)
for row in table(folder / "server.tsv"):
    for k in ("tick", "builds20", "total", "nodes", "index", "waypoint"):
        row[k] = int(row[k])
    for k in ("x", "z", "body", "head", "yaw", "delta", "anim"):
        row[k] = float(row[k])
    data[row["actor"]].append(row)
out = {}
for name, allrows in data.items():
    rows = [r for r in allrows if 0 < r["tick"] <= 480]
    steps = [
        math.hypot(r["x"] - last["x"], r["z"] - last["z"])
        for last, r in zip(rows, rows[1:])
    ]
    moves = [r["tick"] for last, r in zip(rows, rows[1:]) if r["total"] > last["total"]]
    waypoints = [
        r["waypoint"]
        for i, r in enumerate(rows)
        if i == 0 or rows[i - 1]["waypoint"] != r["waypoint"]
    ]
    homefacing = [
        round(diffangle(r["head"], l["head"]), 2) for l, r in zip(rows, rows[1:])
    ]
    bodyfacing = [
        round(diffangle(r["body"], l["body"]), 2) for l, r in zip(rows, rows[1:])
    ]
    movingturns = [v for d, v in zip(steps, bodyfacing) if 0.001 < d < 2]
    headchanges = [(r["tick"], v) for r, v in zip(rows[1:], homefacing) if v > 0.01]
    out[name] = {
        "total_at_240": next(r["total"] for r in rows if r["tick"] == 240),
        "max_builds20": max(r["builds20"] for r in rows),
        "total_in_480": rows[-1]["total"] - rows[0]["total"],
        "rebuild_ticks": moves,
        "positions_first_last": [
            [round(r[k], 2) for k in ("x", "z")] for r in (rows[0], rows[-1])
        ],
        "walked_blocks": round(sum(steps), 2),
        "waypoints": waypoints,
        "reused_samples": sum(r["reused"] == "true" for r in rows),
        "running_goals": dict(Counter(r["goal"] for r in rows if r["goal"])),
        "max_head_yaw_step": max(homefacing, default=0),
        "max_body_yaw_step": max(bodyfacing, default=0),
        "max_moving_body_step": max(movingturns, default=0),
        "last_head_changes": headchanges[-18:],
        "max_walk_anim": max(r["anim"] for r in rows),
        "build_reasons": dict(
            Counter(
                r["reason"] for l, r in zip(rows, rows[1:]) if r["total"] > l["total"]
            )
        ),
    }
report = {"actors": out, "checks": {}}


def check(key, value):
    report["checks"][key] = bool(value)


def near(name, target, radius):
    return (
        min(math.hypot(r["x"] - target[0], r["z"] - target[1]) for r in data[name])
        <= radius
    )


check(
    "ground_patrol_visits_three_points_in_order",
    out["Patrol"]["waypoints"][:4] == [0, 1, 2, 1],
)
patrol_first = []
for r in data["Patrol"]:
    if r["waypoint"] != 0:
        break
    patrol_first.append(r)
if len(patrol_first) > 3:
    drift = max(abs(r["z"] - patrol_first[0]["z"]) for r in patrol_first)
    backward = sum(
        max(0, a["x"] - b["x"]) for a, b in zip(patrol_first, patrol_first[1:])
    )
    report["straight_leg"] = {
        "lateral_max": round(drift, 4),
        "backtracking": round(backward, 4),
    }
    check("straight_waypoint_leg_without_zigzag", drift < 0.08 and backward < 0.08)
check("schedule_reaches_point", near("Schedule", (17.5, -15.5), 1.7))
check("walk_home_reaches_post", near("Home", (1.5, -10.5), 1.6))
check("wander_moves", out["Wander"]["walked_blocks"] > 2)
check("chase_hit", "chase damage tick=" in (folder / "server.txt").read_text())
check(
    "chase_resumes_schedule",
    near("Chase", (2.5, 23.5), 1.9)
    and out["Chase"]["walked_blocks"] > 15
    and data["Chase"][-1]["x"] < 5,
)
check(
    "closed_fence_gate_opened_and_crossed",
    "gate opened" in (folder / "server.txt").read_text()
    and near("Gate", (15.5, -20.5), 1.6),
)
leader = [
    s.strip().split("\t") for s in (folder / "leader.tsv").read_text().splitlines()
]
leader_distance = round(float(leader[169][1]) - float(leader[0][1]), 2)
report["leader_real_forward_walk_blocks"] = leader_distance
normal_walk = round(float(leader[249][1]) - float(leader[189][1]), 2)
report["leader_normal_walk_60ticks"] = normal_walk
if (folder / "walk-player").exists():
    check("regular_walk_crossed_blocks", normal_walk > 8)
    paired = list(zip(leader, data["Follow"]))
    report["follow_dist_at_stimulus_ticks"] = {
        str(i): round(
            math.hypot(
                float(paired[i - 1][0][1]) - paired[i - 1][1]["x"],
                float(paired[i - 1][0][2]) - paired[i - 1][1]["z"],
            ),
            2,
        )
        for i in [40, 100, 160, 190, 210, 230, 250, 300, 350, 480]
    }
check(
    "follow_actual_player_keeps_up",
    leader_distance > 6 and abs(float(leader[-1][1]) - data["Follow"][-1]["x"]) < 4,
)
check("unblocked_schedule_recovers", near("Blocked0", (23.5, -19.5), 1.7))
server_summary = (folder / "server.txt").read_text()
players = int(re.search(r"ready players=(\d+)", server_summary)[1])
expected = (
    {"client-editor.tsv", "client-observer.tsv"}
    if players == 2
    else {"client-editor.tsv"}
)
check(
    "all_expected_clients_recorded",
    {f.name for f in folder.glob("client-*.tsv")} == expected,
)
for f in sorted(folder.glob("client-*.tsv")):
    rows = table(f)
    q = [r for r in rows if r["actor"] == "Patrol"]
    check(
        f.name + "_observed_patrol_motion",
        len(q) > 50
        and max(float(r["x"]) for r in q) - min(float(r["x"]) for r in q) > 5,
    )
    check(f.name + "_limb_animation_active", any(float(r["limb"]) > 0.02 for r in q))
    check(
        f.name + "_navigation_server_only",
        not any(r["clientHasPath"] == "true" for r in rows),
    )
    speeds = [
        math.hypot(float(a["x"]) - float(b["x"]), float(a["z"]) - float(b["z"]))
        for a, b in zip(q[1:], q)
    ]
    if speeds:
        report.setdefault("patrol_client_motion", {})[f.name] = {
            "max_step": round(max(speeds), 3),
            "mean_while_moving": round(
                statistics.mean(s for s in speeds if s > 0.001), 3
            ),
        }
check("server_clean_completion", "COMPLETE" in (folder / "server.txt").read_text())
if "ScriptFinished" in out or "ScriptActive" in out:
    script_log = folder / "script-walk.txt"
    lines = script_log.read_text().splitlines() if script_log.is_file() else []
    for state in ("active", "finished"):
        check(f"second_script_command_after_{state}_path", any(line.startswith(f"PASS {state} script route:") for line in lines))

if mode != "baseline":
    max_blocked = max(out["Blocked" + str(i)]["max_builds20"] for i in range(6))
    check("bounded_blocked_search_rate", max_blocked <= 3)
    check(
        "blocked_crowd_staggered",
        len(
            set(
                x
                for i in range(6)
                for x in out["Blocked" + str(i)]["rebuild_ticks"]
                if 40 < x < 220
            )
        )
        >= 4,
    )
    retries = out.get("Override60", {}).get("rebuild_ticks", [])
    if retries:
        check(
            "per_npc_60_tick_no_jitter_override",
            len(retries) > 3 and all(b - a == 60 for a, b in zip(retries, retries[1:])),
        )
    text = (folder / "old-nbt.txt").read_text()
    check(
        "pre_102_nbt_inherits_new_safe_defaults",
        all(
            s in text
            for s in [
                "OverridePathfinding:0b",
                "PathRecomputeIntervalTicks:20",
                "PathRecomputeJitterTicks:5",
                "PathRetargetBlocks:2.0d",
                "PathStuckTimeoutTicks:80",
                "FollowDistance:4.5f",
                "FollowTeleport:0b",
            ]
        ),
    )
    check(
        "steady_paths_reused",
        sum(out[n]["reused_samples"] for n in ["Follow", "Schedule", "Patrol"]) > 20,
    )
    check(
        "slow_follow_under_three_searches_per_second",
        out["Follow"]["max_builds20"] <= 3,
    )
    for n in ["Gate", "Schedule", "Chase"]:
        check(n + "_stationary_search_rate_bounded", out[n]["max_builds20"] <= 3)
    check("exact_home_post_arrival", near("Home", (1.5, -10.5), 0.5))
    check("bounded_moving_body_turn", out["Patrol"]["max_moving_body_step"] <= 26)
    check(
        "home_turn_finished",
        any(
            abs(diffangle(r["head"], -90)) < 1.1
            and abs(diffangle(r["body"], -90)) < 1.1
            for r in data["Home"]
            if math.hypot(r["x"] - 1.5, r["z"] + 10.5) < 0.55
        ),
    )
    check(
        "no_chase_schedule_oscillation",
        sum(l["goal"] != r["goal"] for l, r in zip(data["Chase"], data["Chase"][1:]))
        <= 7,
    )
    if (folder / "aim").exists():
        for f in sorted(folder.glob("client-*.tsv")):
            role = f.stem.split("-")[1]
            shot = folder / ("hud-shot-" + role + ".txt")
            off = folder / ("hud-off-" + role + ".txt")
            if mode == "disabled":
                check("overlay_" + role + "_off_for_verified_wand_viewer", off.exists())
            elif mode == "enabled":
                check(
                    "overlay_" + role + "_actual_active_node_list",
                    shot.exists()
                    and "Nodes:[" in shot.read_text()
                    and "Reused:1b" in shot.read_text(),
                )
(folder / "analysis.json").write_text(json.dumps(report, indent=2), encoding="utf8")
for key, p in report["checks"].items():
    print(("PASS" if p else "FAIL"), key)
for name in (
    "Follow",
    "Patrol",
    "Home",
    "Schedule",
    "Wander",
    "Chase",
    "Gate",
    "Blocked0",
    "Blocked1",
    "Blocked2",
):
    d = out[name]
    print(
        name,
        "builds_max20",
        d["max_builds20"],
        "total240",
        d["total_at_240"],
        "walked",
        d["walked_blocks"],
        "range",
        d["positions_first_last"],
        "waypoints",
        d["waypoints"][:5],
        "turn",
        d["max_body_yaw_step"],
    )
print("Leader", leader_distance, "blocks")
sys.exit(0 if all(report["checks"].values()) else 2)
