#!/usr/bin/env python3
"""Centuria original assets, authored as procedural geometry. MIT; no game image inputs."""
from pathlib import Path
import math,struct,zlib
ROOT=Path(__file__).resolve().parents[1]
def png(path,w,h,pixel):
 def chunk(name,data):return struct.pack('!I',len(data))+name+data+struct.pack('!I',zlib.crc32(name+data)&0xffffffff)
 raw=b''.join(b'\0'+bytes(v for x in range(w) for v in pixel(x,y)) for y in range(h))
 path.parent.mkdir(parents=True,exist_ok=True)
 path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
# Functional 64x64 UV preview mannequin: navy armor, gold visor and a C chest emblem.
skin=[[(0,0,0,0) for x in range(64)] for y in range(64)]
def rect(x,y,w,h,color):
 for py in range(y,y+h):
  for px in range(x,x+w):skin[py][px]=color
navy=(31,46,61,255);edge=(47,65,79,255);gold=(193,161,106,255);dark=(16,27,39,255)
for r in [(0,0,32,16),(16,16,24,16),(40,16,16,16),(0,16,16,16),(16,48,16,16),(32,48,16,16)]:rect(*r,navy)
rect(8,8,8,8,dark);rect(9,10,6,2,gold);rect(8,14,8,1,edge)
rect(20,20,8,12,edge);rect(20,30,8,2,gold)
for row,mask in enumerate(['01110','11000','11000','11000','01110']):
 for x,v in enumerate(mask):
  if v=='1':rect(21+x,23+row,1,1,gold)
for r in [(44,28,4,3),(36,60,4,3),(4,29,4,3),(20,61,4,3)]:rect(*r,gold)
for r in [(40,8,8,2),(20,40,8,2),(44,38,4,2),(52,54,4,2),(4,45,4,2),(4,61,4,2)]:rect(*r,(193,161,106,220))
png(ROOT/'launcher/src/main/resources/images/skins/centuria-default.png',64,64,lambda x,y:skin[y][x])
# Abstract radial horizon/constellation: no Minecraft textures, structures or screenshots.
w,h=1280,640
def background(x,y):
 nx=x/w;ny=y/h;glow=math.exp(-(((nx-.72)/.42)**2+((ny-.45)/.55)**2)*2)
 r,g,b=12+int(34*glow),20+int(32*glow),27+int(24*glow)
 line=(abs((y-(470-0.13*x))%90)<1.3 and y>270) or (abs((x+0.62*y)%230)<1.2 and y>250)
 if line:r+=12;g+=13;b+=13
 ring=abs(math.hypot(x-930,y-280)-155)
 if ring<1.5:r,g,b=133,113,80
 if 21<(x*37+y*19)%2309<23 and y<400:r,g,b=90,97,99
 return min(r,255),min(g,255),min(b,255),255
png(ROOT/'launcher/src/main/resources/images/home/centuria-horizon.png',w,h,background)
print('Generated original Centuria preview and abstract background')
