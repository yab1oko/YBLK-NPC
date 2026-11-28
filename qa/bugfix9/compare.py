import re,sys
from collections import defaultdict,Counter
from pathlib import Path
D=Path(sys.argv[1]);results=[]
def log(s):results.append(s);print(s)
want=defaultdict(set)
for line in (D/'hits.tsv').read_text().splitlines():
    name,serial,tick,damage=line.split('\t')
    if float(damage)>0:want[name].add(int(serial))
complete=re.search(r'COMPLETE real participants=(\d+) hits=',(D/'server.txt').read_text())
files=list(D.glob('frames-*.tsv'))
kinds={'dwarven_centurion','dwarven_sphere','dwarven_spider','dwarven_spider_guardian'}
valid=bool(complete and len(files)==int(complete[1]) and set(want)==kinds)
for file in files:
    groups=defaultdict(list)
    for line in file.read_text().splitlines():
        phase,kind,tick,serial,age,duration,delta,limb,clips,bones=line.split('\t')
        groups[kind].append((phase,int(tick),int(serial),int(age),int(duration),float(delta),float(limb),clips.split(','),bones.split(',')))
    valid &= set(groups)==kinds
    for kind,frames in groups.items():
        walk={'walk','move_forward','sm_move_forward'};hits=want[kind];hit_poses=set();evidence=Counter();moved=Counter()
        swing_frames=0;moving_frames=0;correct_walk=0;wrong=Counter();override=False
        for phase,tick,serial,age,duration,delta,limb,clips,bones in frames:
            if phase=='walk' and delta>.03:
                moving_frames+=1
                for s in clips:evidence[s]+=1
                for s in bones:moved[s]+=1
                if set(clips)&walk:correct_walk+=1
                else:wrong[str(clips)]+=1
            if phase=='attack' and 0<=age<duration and any('attack' in s or s=='shooting' for s in bones):
                hit_poses.add(serial);swing_frames+=1
            if phase=='override' and 0<=age<duration and 'attack_bow' in bones:override=True
        passing=(moving_frames>=12 and correct_walk>=moving_frames*.9 and any(moved[s]>2 for s in walk) and len(hits)>=3 and not(hits-hit_poses) and ('sphere' not in kind or override))
        log(f'{"PASS" if passing else "FAIL"} {file.name} {kind} moving clip {correct_walk}/{moving_frames} moving bones {str(dict(moved))}; damage serials={sorted(hits)} animated={sorted(hit_poses&hits)} missing={sorted(hits-hit_poses)}; actual={dict(evidence)} wrong={dict(wrong)}; override attack_bow={override}')
        valid&=passing
if (D/'client-failed').exists():valid=False
log('ALL CHECKS PASSED' if valid else 'CHECKS FAILED')
(D/'analysis.txt').write_text('\n'.join(results)+'\n')
sys.exit(0 if valid else 2)
