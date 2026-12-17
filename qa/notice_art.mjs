// Original indexed pixel tiles for the board. One texel = 1/16 block for timber.
// Paper artwork uses its own UV island. No sampling from unrelated block corners.
import { mkdirSync, writeFileSync } from 'node:fs'
import { crc32, deflateSync } from 'node:zlib'
const dest = new URL('../src/main/resources/assets/yblk_npc/textures/block/notice/',import.meta.url)
mkdirSync(dest,{recursive:true})
const be=n=>{const b=Buffer.alloc(4);b.writeUInt32BE(n);return b}
function chunk(id,body) {
 const data=Buffer.concat([Buffer.from(id),body])
 return Buffer.concat([be(body.length),data,be(crc32(data))])
}
function tile(name,pixels,colors) {
 const rows=[]
 if(pixels.length!==16)throw Error(name)
 for(const line of pixels){
  if(line.length!==16)throw Error(name+':'+line)
  rows.push(0)
  for(const key of line){
   if(key===' '){ rows.push(0,0,0,0);continue }
   const hex=colors[key]
   if(!hex)throw Error(name+' '+key)
   rows.push(...Buffer.from(hex,'hex'),255)
  }
 }
 writeFileSync(new URL(name+'.png',dest), Buffer.concat([
  Buffer.from([137,80,78,71,13,10,26,10]),
  chunk('IHDR',Buffer.concat([be(16),be(16),Buffer.from([8,6,0,0,0])])),
  chunk('IDAT',deflateSync(Buffer.from(rows))),chunk('IEND',Buffer.alloc(0))]))
}
const amber=['352217','54311c','6d4223','845128','99602f','af763d','c78d4b','e2ad62']
const cocoa=['281b15','3b241a','4b2d1f','5a3725','67402b','764c30','8c5c37','9c7048']
const board=[
 '6665556666555566','4344444433444554','4555434444433444','3333332233333333',
 '1111111111111111','5556655555566655','4443444444444344','3333443333444333',
 '4444433444333444','2222222222222222','6665555666655555','5444444444554444',
 '4444443334444455','3443333334433333','4444333444344444','2222222222222222']
// Tile courses break at both the horizontal seam and the rail.
tile('slats',[
 '5555455555556555','4444443444444444','4444333445544444','3333333334333333',
 '6555555555555556','5444444444444434','4444344444334444','3333333333333333',
 '5555555566655555','4444444444444444','3344444444444333','3333333323333333',
 '5556555555555555','4444444455544444','4444333444444444','3333333333333333'
],cocoa)
const beam=[
 '1644433445344431','1653434455344531','1553444355444531','1553444354444531',
 '1553443354444431','1653443344434431','1653444444434431','1653444454434431',
 '1654445454335431','1553445454335431','1543445454435431','1543444454435431',
 '1643444454435431','1653444354435431','1653444354434431','1653444354434431']
tile('post',beam.map(row=>'135423'+row.slice(6)),amber)
tile('rail',beam.map((_,y)=>beam.map(row=>row[y]).join('')),amber)
tile('rim',board,amber)
tile('iron',[
 'aaaaaaaaaaaaaaaa','abbabbabbabbabba','acccbbbcbbcccbbb','acccbbbccbbbcbbb',
 'bcccbbbcbbbccbbb','acccbbbcbbbbbbbb','accbbbbcbbbccbbb','acccbbbcbbcccbbb',
 'abbbbbbcbbbbbbbb','acccbcccccbccbbb','bcccbbbccbbbbbbb','acccbbbccbbccbbb',
 'acccbbbbbbbccbbb','acccbcccccbccbbb','acccbbbccbbbbbbb','bbbbbbbbbbbbbbbb'
],{a:'adaeaa',b:'545457',c:'78797d'})
// Transparent silhouettes double as the row limits for raised paper edges.
const paper={c:'a56b3c',s:'d3a054',p:'f5db94',h:'fff2bd',a:'e9c477',i:'5d3426',d:'936039',l:'bf8446',
 r:'8f211e',R:'d4371c',o:'ff8040',y:'ffd85c',g:'608251',G:'a6b765',b:'256276',B:'619fa7',u:'abd3cb',
 m:'77412e',t:'35748e',T:'469690',w:'f9f5d6',k:'412c2a'}
const ivory={...paper,c:'a9875e',s:'d9bb89',p:'f6e8c6',h:'fffae7',a:'e9d8b1',d:'987451',l:'b69d79',i:'613e35'}
const parchment={...paper,p:'f5ce80',a:'ebb464',s:'ca8748',c:'945230',h:'ffdf97'}
const styles={
 // A sealed letter with a folded corner, wax impression and split ribbons.
 letter:[
 ' shhhhhshhhhh   ',
 ' hpapppappphs   ',
 'shpppppppphhsd  ',
 'hpppppppphwwsdd ',
 'hpiiipiiissssssm',
 'hpppppppppppppas',
 'hpddpdddppdddpps',
 'hpppppppppppppas',
 'hpdddddppdppRRp ',
 'appppppppppRoor ',
 'hpddpdppppRoRRrr',
 'happppppppRRyRrr',
 ' sapsapapppRrrrc',
 ' ccsssssssrRrrs ',
 '          rR rr ',
 '          r   r '],
 // Cream delivery bill with a folded corner and tally marks.
 bill:[
 '   shhhhhhshhhhs',
 '  hhspppppapppps',
 ' hwwsppiippiiips',
 'hssscpppppppppas',
 'hpbbppddpdppddps',
 'hpbBppppppppppps',
 'happapdddpdpppas',
 'csaspppapppssssc',
 '  ccsssscssc    '],
 // The land, lagoon and route are drawn on a continuous sheet across two creases.
 map:[
 '  shhhhs  shhh  ',
 ' shppppahhppphas',
 'hpappppappppppas',
 'hpsbBBuuppapppcs',
 'hpBbBupppsspppah',
 'hpbuupssGhsspuus',
 ' aBpsGGGpppGBBps',
 'hpuGsGpppdpsuBps',
 'hpsapppdiappuBps',
 'hpGppidapppRprps',
 'hpuGdipapGpoRpps',
 'spuipssGGppRpRps',
 'hpuBuuusspuBBbpa',
 'hpsbbBBBbBBuupas',
 ' sappppappaaass ',
 ' csssc cscccs   '],
 scrap:[' shhhs','hpppps','hpppas','hpidps','hpppps','hpddps','happps','sasps ',' ccs  '],
 // Wide sea-blue courier stub with a tiny compass rose.
 ticket:[
 '  hhshhhhhhhhh  ',
 ' htBBBBBBtBBBtsh',
 'htbbbuubbbbbbbts',
 'htbbuuwubbuuubts',
 ' tbuuwwuubbbubt ',
 'htbbuwuubuuubbts',
 'htbbbuubbbbbbbts',
 ' shtttttttttths ',
 '   sssccsscccs  '],
 // Sun-scorched wanted poster. A skull in ink, tally and a gold reward.
 bounty:[
 ' shhhhsshhhshhs ',
 'happpppappppppas',
 'hpRRrRrprRprrRps',
 ' ssssssssssssss ',
 'hpaapkiikkpppaas',
 'hpapiiiiiiiippas',
 'hpakiikkiikkipas',
 'hpakppkiikppipas',
 ' apkiikppkiikpa ',
 'hpapkkiiiikkppas',
 'hpappkpkpkppppas',
 'hpssssssssssssc ',
 'hpoyopddpdddppas',
 'haoyoppppppppass',
 'csasssaapssaasc ',
 ' cc  ccssc cc   '],
 // Naval orders with an anchor in indigo and curled, gilded ends.
 scroll:[
 'dshhhhhhshhhhhsd',
 'caaaaaaaaaaaaaac',
 ' csssssbBsssssc ',
 ' happpbwpbpppas ',
 ' hpppppbbppppps ',
 ' hpppbbbbbbppps ',
 ' hppbppbbppbpps ',
 ' hppbbpbbpbbpas ',
 ' happpbbbbpppps ',
 ' hsaaapbbpaaaas ',
 ' hpddppddpdddps ',
 ' happpppappppas ',
 ' hpdddpddddppps ',
 ' shhhhhhhhhhhhs ',
 'caaaaaaaaaaaaaac',
 'dcssssscsssssscd']
}
for(const [k,v] of Object.entries(styles)){
 const width=k==='scrap'?6:16
 for(const line of v)if(line.length!==width)throw Error(k+' ['+line+'] '+line.length)
 const colors=['letter','scrap','bill','ticket'].includes(k)?ivory:k==='bounty'?parchment:paper
 const rows=v.map(line=>line.padEnd(16,' '));while(rows.length<16)rows.push(' '.repeat(16))
 if(v.length<16){
  const centered=Array(16).fill(' '.repeat(16))
  v.forEach((line,i)=>{centered[i+3]=(' '.repeat((16-width)/2)+line).padEnd(16,' ')})
  tile(k+'_icon',centered,colors)
 }
 tile(k,rows,colors)
}
// The block uses a separate 1:1 drawing, never the scaled inventory icon.
// Padding around each island samples the nearest coloured texel at lower mips.
const notices={
 letter:[' hhhhhhhh ','shppppphas','hpppppphhs','hpiipiipss','hpppppppps','hpddpddpps','hpppppppas','hpddddprrs','happpprRor',' sssssrrrr','      rR r','      r  r'],
 bill:[' shhhhhhhhs','hhsppiipips','hssppppppas','hbppddpddps','happppppaps',' cssscsssc '],
 map:[' shhshhhs ','hpbuppppas','hpurpGpsps','hbsGGpsuBs','huGppdpBbs','aupsdppuus','hGdipprprs','hupsGGpRps','hpBuuurprc',' csccsssc '],
 scrap:['hp','pi','sc'],
 bounty:[' shhhhhs ','hpRRprRRs','sppiiipps','hpiiiiiis','hippiipis','hiiipiiis','hapiiipps','hpipipips','sddpddpds','hpyypapas',' cssscss '],
 scroll:['shhhhhhhsd','csassssssc',' hpppbpps ',' hppbwbps ',' hpppbpps ',' hpbbbbbs ',' hpbpbpbs ',' happbbps ',' hpppbpps ',' hpddpdds ',' hpapppps ',' hpddpdds ','shhhhhhhhs','dcsssssscd'],
 ticket:[' hhhhhs ','htbuwbbt','htuwuubt',' stttts ']
}
for(const [k,v] of Object.entries(notices)){
 const w=v[0].length
 const palette=['letter','scrap','bill','ticket'].includes(k)?ivory:k==='bounty'?parchment:paper
 const rows=Array.from({length:16},(_,i)=>{
  const row=v[Math.min(i,v.length-1)]
  if(row.length!==w)throw Error(k+' ['+row+'] '+row.length)
  return Array.from({length:16},(_,j)=>{
   const x=Math.min(j,w-1)
   if(row[x]!==' ')return row[x]
   for(let r=1;r<w;r++)for(const p of [x-r,x+r])if(row[p] && row[p]!==' ')return row[p]
   throw Error(k)
  }).join('')
 })
 tile(k+'_board',rows,palette)
}
process.stdout.write(JSON.stringify(notices))
for (const [name,color] of Object.entries({dark:'34261e',iron_edge:'43424a',light:'d6dbd6',steel:'838893',grip:'68341e',wrap:'b77037',bronze:'c49c50',shine:'ffe49b',paper_edge:'b9874c',paper_light:'ffedbd',ice:'e3ffff',blade:'96bdd0',blue_edge:'436077',wine:'792726',leather:'411e22',copper:'9a5429',gold:'eeb448',ink:'2c2424'})){
 tile(name, Array(16).fill('x'.repeat(16)),{x:color})
}

// Paint the reflection and studs on their respective surfaces. Extra overlay
// boxes used to share planes with the model, especially in the item preview.
for (const [name,color] of [['steel_facet','838893'],['blue_facet','436077']])
 tile(name,Array(16).fill('ddddddddhhhhhhhh'),{d:color,h:'d6dbd6'})
tile('grip_studs',Array.from({length:16},(_,i)=>[2,3,12,13].includes(i)?'bbbbbbssssbbbbbb':'bbbbbbbbbbbbbbbb'),
     {b:'68341e',s:'aaa9a1'})
