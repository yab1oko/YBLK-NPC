"""Regenerate the multipart board, inventory art and server hit geometry."""
from pathlib import Path
import json
import subprocess
root=Path(__file__).resolve().parents[1]/'src/main'
assets=root/'resources/assets/yblk_npc'
art=json.loads(subprocess.check_output(['node',str(Path(__file__).with_name('notice_art.mjs'))]))
# Board units are pixels. Parts 5,4,3 are always occupied on a fresh board.
layouts=[
 [(10,8.55,8,4,-22.5,'ticket'),(19,25,2,3,22.5,'scrap'),(37.1,8.3,11,6,0,'bill'),
  (10,18,10,10,0,'map'),(23.4,14.4,10,14,22.5,'scroll'),(36.8,19.7,10,12,-22.5,'letter')],
 [(11,8,11,6,0,'bill'),(25,8.4,8,4,22.5,'ticket'),(31,24,2,3,0,'scrap'),
  (11.45,19.5,10,12,-22.5,'letter'),(23.7,18,10,10,0,'map'),(37,14,9,11,22.5,'bounty')],
 [(11,11.85,9,11,22.5,'bounty'),(18,18,2,3,-22.5,'scrap'),(37.1,8.3,11,6,0,'bill'),
  (11,22,8,4,0,'ticket'),(24,15,10,12,-22.5,'letter'),(37,19,10,10,0,'map')]
]
variants=['letter','bill','map','scrap','bounty','scroll','ticket']
def texture(key): return 'yblk_npc:block/notice/'+key
def emit(path,data):
    (assets/path).write_text(json.dumps(data,indent=2,ensure_ascii=False)+'\n',encoding='utf8')
def box(x,y,z,w,h,d,key,rot=None,uv=None,front=False):
    a=[round(v,4) for v in (x,y,z)]
    b=[round(v,4) for v in (x+w,y+h,z+d)]
    assert min(a)>=-16 and max(b)<=32 and min(w,h,d)>0
    faces={}
    for side in ('north',) if front else ('north','south','east','west','up','down'):
        u,v=(d,h) if side in ('east','west') else (w,d) if side in ('up','down') else (w,h)
        rect=uv if uv and side in ('north','south') else [0,0,min(u,16),min(v,16)]
        faces[side]={'uv':[round(v) for v in rect] if uv and side in ('north','south') else [0,0,max(1,round(min(u,16))),max(1,round(min(v,16)))],'texture':'#'+key}
    piece={'from':a,'to':b,'faces':faces}
    if rot: piece['rotation']=rot
    elements.append(piece)
def check_faces(name):
    # A model may contain adjoining parts, but it must never draw two
    # overlapping faces on the same plane with the same outward normal.
    planes={}
    for part in elements:
        rotation=part.get('rotation',{})
        for face,material in part['faces'].items():
            f=('west','down','north','east','up','south').index(face)
            axis=f%3
            plane=part['to' if f>=3 else 'from'][axis]
            key=(json.dumps(rotation,sort_keys=True),face,plane)
            earlier=planes.setdefault(key,[])
            for other in earlier:
                if all(min(part['to'][k],other['to'][k])>max(part['from'][k],other['from'][k])
                       for k in range(3) if k!=axis):
                    raise ValueError(f"{name}: overlapping {face} faces {material} / {other['faces'][face]}")
            earlier.append(part)

def write(name):
    check_faces(name)
    keys=sorted({f['texture'][1:] for e in elements for f in e['faces'].values()})
    model=dict(parent='minecraft:block/block',ambientocclusion=False,
               textures={'particle':texture('slats'),**{k:texture(k) for k in keys}})
    raw=json.dumps(model,indent=2)[:-2]+',\n  "elements": [\n    '+',\n    '.join(json.dumps(e) for e in elements)+'\n  ]\n}\n'
    (assets/'models/block'/(name+'.json')).write_text(raw,encoding='utf8')
    if name=='notice_board':return
    for i,face in enumerate(['north','east','south','west']):
        when=dict(part=str(part),facing=face)
        if name.startswith('board_note'):when.update(posted='true',layout=str(index))
        states.append(dict(when=when,apply=dict(model='yblk_npc:block/'+name,y=i*90)))
def bolt(cx,y,z,rot=None,size=1.28):
    a=size
    box(cx-a*.5,y-a*.5,z,a,a,.54,'iron_edge',rot)
    box(cx-a*.42,y-a*.27,z-.13,a*.78,a*.76,.14,'steel',rot)
    box(cx-a*.28,y+a*.13,z-.2,a*.58,a*.28,.08,'light',rot,front=True)
def frame(col,upper):
    # One texel per block pixel on every face, including narrow end grain.
    # The rail covers the joint rather than sharing a plane with the panel.
    lo,hi=(0,12) if upper else (4,16)
    x0=4 if col==0 else 0
    x1=12 if col==2 else 16
    box(x0,lo,5.75,x1-x0,hi-lo,3.8,'slats',uv=[16-x1,16-hi,16-x0,16-lo])
    if upper:
        box(x0,12,4.6,x1-x0,2,6,'rail',uv=[16-x1,4,16-x0,6])
        box(0,14,3.5,16,2,8,'rim',uv=[0,0,16,2])
    else:
        box(x0,1.5,4.65,x1-x0,2.5,6,'rail',uv=[16-x1,1,16-x0,3.5])
    if col!=1:
        x=0 if col==0 else 12
        h=14 if upper else 16
        box(x,0,3.8,4,h,7.5,'post',uv=[1,0,5,h])
        for face in ('south','east','west'):
            elements[-1]['faces'][face]['uv']=[1,0,5 if face=='south' else 9,h]
        bolt(x+2,12.35 if upper else 2.85,3.39,size=1.05)

def decoration(cx,cy,h,depth,style):
    # The origin sits in the map. All parts use a single out-of-plane
    # rotation, and the buried end extends through the sheet into the wood.
    tx,ty=cx,cy+h/2-4.15
    pivot=dict(axis='x',angle=-45,origin=[tx,ty,depth])
    def part(y,w,height,d,material):
        box(tx-w/2,ty+y,depth-d/2,w,height,d,material,pivot)
    grip,trim,blade=[('grip','iron_edge','steel'),('iron_edge','steel','blue_edge'),('wrap','grip','steel')][style]
    box(tx-.94,ty-.26,depth-.06,1.88,.5,.06,'paper_edge',front=True)
    part(-1.45,1.12,2.3,.28,blade)
    part(.85,1.52,3.1,.28,blade)
    for face in ('north','south'):
        elements[-1]['faces'][face]={'uv':[0,0,16,16] if face=='north' else [16,0,0,16],
            'texture':'#blue_facet' if style==1 else '#steel_facet'}
    if style!=2:part(3.95,2.18 if style==1 else 1.95,.49,.95,trim)
    else:part(3.95,1.35,.49,.94,'bronze')
    part(4.44,1.04,3.55,1.03,grip)
    if style!=0:part(7.99,1.19,.47,1.14,trim)
    if style==0:
        for face in ('north','south'):
            elements[-1]['faces'][face]={'uv':[0,0,16,16],'texture':'#grip_studs'}

def paper_bands(key):
    # Merge identical spans. Notches and split tails are empty all the way to
    # the timber, with a matching silhouette for the item's transparent pixels.
    import re
    rows=art[key]
    spans={}
    for i,row in enumerate(rows):
        for run in re.finditer(r'\S+',row):
            span=run.span()
            if span in spans and spans[span][-1][1]==i:spans[span][-1][1]+=1
            else:spans.setdefault(span,[]).append([i,i+1])
    for (a,b),ranges in spans.items():
        for top,bottom in ranges:yield a,top,b,bottom

def notice(row,cx,cy,depth):
    _,_,w,h,angle,key=row
    rot=dict(axis='z',angle=angle,origin=[cx,cy,depth]) if angle else None
    x,y=cx-w/2,cy-h/2
    assert len(art[key])==h and len(art[key][0])==w
    sx=sy=1
    for a,top,b,bottom in paper_bands(key):
        # North-face UVs run right-to-left in local block coordinates.
        u,v=x+w-b*sx,y+h-bottom*sy
        width,height=(b-a)*sx,(bottom-top)*sy
        box(u+.15,v-.28,depth+.36,width,height,.03,'dark',rot,front=True)
        box(u,v,depth,width,height,.14,'paper_edge',rot)
        elements[-1]['faces']['north']={'uv':[a,top,b,bottom],'texture':'#'+key+'_board'}
    sx,sy=w/16,h/(9 if key=='bill' else 16)
    def raised(u,v,a,b,offset,skin):
        box(x+w-(u+a)*sx,y+h-(v+b)*sy,depth-offset,a*sx,b*sy,offset,skin,rot)
        del elements[-1]['faces']['south']
    if key=='map':
        decoration(cx,cy,h,depth,index)
        return
    if key=='scroll':
        for v in (0,13):
            raised(0,v+.3,16,1.95,.36,'paper_edge')
            raised(.4,v+.35,15.2,1.4,.51,'paper_light')
            raised(.2,v+1.6,15.6,.51,.55,'bronze')
            for u in (-.18,15.40):raised(u,v+.32,.78,1.96,.61,'copper')
    elif key=='letter':
        # Recessed seal, highlight and lifted triangular corner.
        raised(11,10,3,3,.22,'wine')
        for u in (10,14):raised(u,11,1,1,.15,'wine')
        raised(12,10.5,1,1,.32,'gold')
        for i in range(3):raised(10+i,3-i,3-i,1,.11+.07*i,'paper_light')
    elif key=='bill':
        for i in range(3):raised(i+1,3-i,3-i,1,.10+.06*i,'paper_light')
    a=.56 if key=='scrap' else .80 if key in ('bill','ticket') else .99
    bolt(cx+(w*.10 if key=='ticket' else 0),cy+h/2-a*(1.90 if key=='scroll' else .82),depth-.50,rot,a)
states=[]
inventory=[]
for part in range(6):
    elements=[]
    col=part%3
    upper=part>=3
    frame(col,upper)
    write(f'board_panel_{part}')
    def add_preview():
        import copy
        for e in copy.deepcopy(elements):
            for point in [e['from'],e['to']]+([e['rotation']['origin']] if 'rotation' in e else []):
                point[:]=[round(8+(v+offset)*.31,4) for v,offset in zip(point,[col*16-24,(16 if upper else 0)-16,-8])]
            inventory.append(e)
    add_preview()
    for index,layout in enumerate(layouts):
        elements=[]
        row=layout[part]
        notice(row,row[0]-col*16,row[1]-part//3*16,5.16-.024*part)
        write(f'board_note_{part}'+(f'_{index}' if index else ''))
        if index==0:add_preview()
elements=inventory
write('notice_board')
emit('blockstates/notice_board.json',dict(multipart=states))
geometry="""package com.ksorgh.yblknpc.role;

// Generated by qa/notice_models.py alongside the rotated block models.
record BoardPaper(double x, double y, double width, double height, double angle, int model) {
    static final BoardPaper[][] LAYOUTS = {
"""
for layout in layouts:
    geometry+='        {\n'+''.join('            new BoardPaper('+', '.join(map(str,(*row[:5],variants.index(row[5]))))+'),\n' for row in layout)+'        },\n'
geometry+="""    };

    // Each bit corresponds to a painted pixel, including split ribbon tails.
    private static final int[][] MASKS = {
"""
for key in variants:
    masks=[sum(1<<i for i,c in enumerate(line) if c!=' ') for line in art[key]]
    geometry+='        {'+', '.join(hex(mask) for mask in masks)+'}, // '+key+'\n'
geometry+="""    };
    private static final int[] COLUMNS = {"""+', '.join(str(len(art[key][0])) for key in variants)+"""};

    boolean contains(double u, double v) {
        double a=Math.toRadians(angle), c=Math.cos(a), s=Math.sin(a);
        double dx=u-x, dy=v-y;
        int[] rows=MASKS[model];
        int column=(int)Math.floor((0.5-(dx*c+dy*s)/width)*COLUMNS[model]);
        int row=(int)Math.floor((0.5-(dy*c-dx*s)/height)*rows.length);
        return column>=0 && column<COLUMNS[model] && row>=0 && row<rows.length
            && (rows[row] & (1<<column))!=0;
    }
}
"""
(root/'java/com/ksorgh/yblknpc/role/BoardPaper.java').write_text(geometry,encoding='utf8')
names=['quest_note','quest_note_wide','quest_note_map','quest_note_scrap','quest_note_bounty','quest_note_scroll','quest_note_ticket']
for i,key in enumerate(variants):
    icon=key+'_icon' if key in ('bill','scrap','ticket') else key
    data=dict(parent='minecraft:item/generated',textures={'layer0':texture(icon)})
    if i==0:data['overrides']=[dict(predicate={'custom_model_data':n},model='yblk_npc:item/'+names[n]) for n in range(1,len(names))]
    emit('models/item/'+names[i]+'.json',data)
