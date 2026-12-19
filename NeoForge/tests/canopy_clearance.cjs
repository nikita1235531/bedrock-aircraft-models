// From an extracted release directory run Check with -Dclearance=true on
// assets/flightblocks/models/bedrock/vehicle/*.geo.json before this test.
// Proper crossings only: the closed gasket deliberately touches the sill.
// Triangle BVH in model pixels. Check each arm of the reversible pose curve once.
const fs=require("fs"),N=Number(process.argv[2]||480),eps=.0001
function sub(a,b){return [a[0]-b[0],a[1]-b[1],a[2]-b[2]]}
function dot(a,b){return a[0]*b[0]+a[1]*b[1]+a[2]*b[2]}
function cross(a,b){return [a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]]}
function tri(name,p){
 let u=sub(p[1],p[0]),v=sub(p[2],p[0]),n=cross(u,v),r=Math.sqrt(dot(n,n))
 if(r<1e-8)return
 return {name,p,u,v,n:n.map(a=>a/r),lo:[0,1,2].map(j=>Math.min(p[0][j],p[1][j],p[2][j])),hi:[0,1,2].map(j=>Math.max(p[0][j],p[1][j],p[2][j]))}
}
function tree(ts){
 let lo=[Infinity,Infinity,Infinity],hi=[-Infinity,-Infinity,-Infinity]
 for(let t of ts)for(let k=0;k<3;k++){lo[k]=Math.min(lo[k],t.lo[k]);hi[k]=Math.max(hi[k],t.hi[k])}
 if(ts.length<=6)return {lo,hi,ts}
 let w=sub(hi,lo),k=w.indexOf(Math.max(...w))
 ts.sort((a,b)=>a.lo[k]+a.hi[k]-b.lo[k]-b.hi[k])
 let i=ts.length>>1
 return {lo,hi,a:tree(ts.slice(0,i)),b:tree(ts.slice(i))}
}
function overlaps(t,b){
 for(let i=0;i<3;i++)if(t.lo[i]>b.hi[i]||b.lo[i]>t.hi[i])return false
 return true
}
function cut(a,b){
 let h=a.p.map(p=>dot(sub(p,b.p[0]),b.n))
 if(Math.min(...h)>=-eps||Math.max(...h)<=eps)return false
 for(let i=0;i<3;i++){
 let j=(i+1)%3;if(h[i]*h[j]>0||h[i]==h[j])continue
 let t=h[i]/(h[i]-h[j]),p=a.p[i].map((x,k)=>x+t*(a.p[j][k]-x)),v=sub(p,b.p[0])
 if(dot(cross(b.u,v),b.n)>1e-7&&dot(cross(v,b.v),b.n)>1e-7&&dot(cross(sub(b.p[2],b.p[1]),sub(p,b.p[1])),b.n)>1e-7)return p
 }
}
for(let file of ['mig_29','su_24m','su_30','su_33','su_34'].map(id=>id+'.geo.json.parts')){
 let id=file.split('.')[0],bs=JSON.parse(fs.readFileSync('assets/flightblocks/models/bedrock/vehicle/'+id+'.geo.json'))['minecraft:geometry'][0].bones
 let [,Y,Z]=bs.find(b=>b.name=='move_fb_canopy').pivot
 let move=bs.filter(b=>b.parent=='move_fb_canopy').map(b=>b.name),fixed=[],moving=[]
 for(let [name,v,q] of JSON.parse(fs.readFileSync(file))){

 for(let [o,stride] of [[v,3],[q,4]]){
 let p=o.positions
 for(let i=0;i<p.length;i+=stride*3){
 let vs=[];for(let j=i;j<i+stride*3;j+=3)vs.push([-16*p[j],16*p[j+1],16*p[j+2]])
 for(let k=1;k<stride-1;k++){
 let t=tri(name,[vs[0],vs[k],vs[k+1]]);if(!t)continue
 if(move.includes(name))moving.push(t)
 else fixed.push(t)
 }
 }
 }
 }
 let stats={},step=0,root;
 function check(t,b){
 if(!overlaps(t,b))return
 if(!b.ts){check(t,b.a);check(t,b.b);return}
 for(let r of b.ts){
 if(!overlaps(t,r))continue
 let p=cut(t,r)||cut(r,t);if(!p)continue
 let key=t.name+' / '+r.name
 let s=stats[key]??={lo:step,hi:step,frames:{},pmin:p.slice(),pmax:p.slice()}
 s.hi=step;s.frames[step]=(s.frames[step]||0)+1
 for(let k=0;k<3;k++){s.pmin[k]=Math.min(s.pmin[k],p[k]);s.pmax[k]=Math.max(s.pmax[k],p[k])}
 }
 }
 if(bs.some(b=>b.name==='move_fb_windscreen')){
   const front= fixed.filter(t=>t.name==='move_fb_windscreen')
   root=tree(fixed.filter(t=>!['move_fb_windscreen','pilot_windshield_frame','pilot_windshield_rail'].includes(t.name)))
   for(let t of front)check(t,root)
 }
 root=tree(fixed)
 for(step=0;step<=N;step++){
 let f=step/N,angle=f*f*(3-2*f)*(id=='su_30'?34*Math.PI/180:id=='su_33'?48*Math.PI/180:.79),c=Math.cos(angle),s=Math.sin(angle)
 for(let t of moving){
 let a=tri(t.name,t.p.map(([x,y,z])=>[x,Y+(y-Y)*c-(z-Z)*s,Z+(z-Z)*c+(y-Y)*s]))
 if(a)check(a,root)
 }
 }
 console.log(id, moving.length, fixed.length, N+1, 'poses, pairs:',Object.keys(stats).length);if(!moving.length||!fixed.length||Object.keys(stats).length)process.exitCode=1
 for(let [k,v] of Object.entries(stats))console.log(k,v.lo,v.hi,...[v.pmin,v.pmax].map(p=>p.map(x=>+x.toFixed(2)).join(',')))
 fs.writeFileSync(id+'.report.json',JSON.stringify(stats))
}
