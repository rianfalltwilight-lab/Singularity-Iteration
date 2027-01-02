# sheet.py OUT.jpg COLS FILE... : pictures side by side
import sys
from PIL import Image
o,c,f=sys.argv[1],int(sys.argv[2]),sys.argv[3:]; ims=[Image.open(x).convert("RGB") for x in f]; W=1920//c; H=W*ims[0].height//ims[0].width; r=-(-len(ims)//c); s=Image.new("RGB",(W*c,H*r))
for i,m in enumerate(ims): s.paste(m.resize((W,H),Image.LANCZOS),((i%c)*W,(i//c)*H))
s.save(o,quality=90)
