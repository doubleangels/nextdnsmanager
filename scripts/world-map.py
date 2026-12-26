# Builds app/src/main/res/raw/world_map.txt from world-atlas countries-110m.json (npm pack world-atlas@2).
# Usage: python3 scripts/world-map.py countries-110m.json app/src/main/res/raw/world_map.txt (needs pycountry).
import json, math, sys, pycountry
topo=json.load(open(sys.argv[1]))
sc=topo["transform"]["scale"]; tr=topo["transform"]["translate"]
arcs=[]
for arc in topo["arcs"]:
    x=y=0; pts=[]
    for dx,dy in arc:
        x+=dx; y+=dy; pts.append((x*sc[0]+tr[0], y*sc[1]+tr[1]))
    arcs.append(pts)
def arc(i): return arcs[i] if i>=0 else arcs[~i][::-1]
def ring(idx):
    pts=[]
    for i in idx:
        a=arc(i); pts.extend(a if not pts else a[1:])
    return pts
def proj(lon,lat):
    l=math.radians(lon); f=math.radians(lat); f2=f*f; f4=f2*f2
    x=l*(0.870700-0.131979*f2-0.013791*f4+0.003971*f2*f4*f4-0.001529*f4*f4*f4)
    y=f*(1.007226+0.015085*f2-0.044475*f2*f4+0.028874*f4*f4-0.005916*f2*f4*f4)
    return x,y
def dp(pts,eps):
    if len(pts)<3: return pts
    (x1,y1),(x2,y2)=pts[0],pts[-1]; dx,dy=x2-x1,y2-y1; n=math.hypot(dx,dy) or 1e-9
    i,dmax=0,0
    for k in range(1,len(pts)-1):
        d=abs(dy*pts[k][0]-dx*pts[k][1]+x2*y1-y2*x1)/n
        if d>dmax: i,dmax=k,d
    if dmax>eps: return dp(pts[:i+1],eps)[:-1]+dp(pts[i:],eps)
    return [pts[0],pts[-1]]
names={"Kosovo":"XK","N. Cyprus":"CY","Somaliland":"SO","Siachen Glacier":None}
X0,_=proj(-180,0); X1,_=proj(180,0); _,Y1=proj(0,84); _,Y0=proj(0,-58)
W=1000; H=round(W*(Y1-Y0)/(X1-X0))
out=[]; missing=[]
for g in topo["objects"]["countries"]["geometries"]:
    nm=g["properties"]["name"]
    if nm=="Antarctica" or "arcs" not in g: continue
    code=None
    if "id" in g:
        c=pycountry.countries.get(numeric=g["id"]); code=c.alpha_2 if c else None
    if code is None: code=names.get(nm)
    if code is None: missing.append(nm); continue
    polys=g["arcs"] if g["type"]=="MultiPolygon" else [g["arcs"]]
    d=[]
    for poly in polys:
        for r in poly:
            raw=ring(r); un=[raw[0]]
            for lon,lat in raw[1:]:
                prev=un[-1][0]
                while lon-prev>180: lon-=360
                while lon-prev<-180: lon+=360
                un.append((lon,lat))
            mean=sum(p[0] for p in un)/len(un)
            if mean>180: un=[(a-360,b) for a,b in un]
            if mean<-180: un=[(a+360,b) for a,b in un]
            pts=[proj(*p) for p in un]
            pts=[((x-X0)/(X1-X0)*W,(Y1-y)/(Y1-Y0)*H) for x,y in pts]
            far=max(range(len(pts)),key=lambda k:(pts[k][0]-pts[0][0])**2+(pts[k][1]-pts[0][1])**2)
            pts=dp(pts[:far+1],0.6)[:-1]+dp(pts[far:],0.6)
            pts=[(round(x),round(y)) for x,y in pts]
            q=[pts[0]]
            for p in pts[1:]:
                if p!=q[-1]: q.append(p)
            if len(q)<3: continue
            px,py=q[0]
            seg=[]
            for x,y in q[1:]:
                seg.append("%d %d"%(x-px,y-py)); px,py=x,y
            d.append("M%d %d"%q[0]+"l"+" ".join(seg)+"z")
    if d: out.append(code+"|"+"".join(d))
print("missing",missing,file=sys.stderr)
print("size",W,H,file=sys.stderr)
open(sys.argv[2],"w").write("%d %d\n"%(W,H)+"\n".join(out)+"\n")
