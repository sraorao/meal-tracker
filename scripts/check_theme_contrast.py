#!/usr/bin/env python3
"""WCAG contrast check for the section colours in ui/theme/Theme.kt (keep the two in step)."""
def lum(h):
    h=h.lstrip('#'); c=[int(h[i:i+2],16)/255 for i in (0,2,4)]
    c=[x/12.92 if x<=0.03928 else ((x+0.055)/1.055)**2.4 for x in c]
    return 0.2126*c[0]+0.7152*c[1]+0.0722*c[2]
def cr(a,b):
    la,lb=sorted([lum(a),lum(b)],reverse=True); return (la+0.05)/(lb+0.05)
# name: (container, ink, accent, onAccent, wash)
light={
 'peach':('#FFE2D1','#5C2A12','#A3471F','#FFFFFF','#FFF7F2'),
 'mint':('#D3F0E0','#11432C','#276B4B','#FFFFFF','#F3FBF6'),
 'lavender':('#E6DFF8','#33245C','#6650AE','#FFFFFF','#F7F4FD'),
 'sky':('#D6E8F7','#15395A','#2D6A99','#FFFFFF','#F3F8FD'),
 'butter':('#FCEDBE','#47380A','#7E6210','#FFFFFF','#FEFAEE'),
}
dark={
 'peach':('#4A2F25','#FFDCCB','#FFB596','#4A1A05','#1E1714'),
 'mint':('#21402F','#C8EED9','#8ED6AE','#0A3420','#131B16'),
 'lavender':('#352D4E','#E4DBFB','#C6B6F7','#2A1A5A','#18161E'),
 'sky':('#22374A','#CFE4F7','#9DC9EE','#0D3150','#13181E'),
 'butter':('#433819','#F8E8B6','#E5C76B','#3A2C00','#1B1912'),
}
for mode,p in (('light',light),('dark',dark)):
    for n,(c,i,a,oa,w) in p.items():
        print(mode,n,'ink/cont %.1f'%cr(i,c),'onAcc/acc %.1f'%cr(oa,a),'acc/cont %.1f'%cr(a,c),'acc/wash %.1f'%cr(a,w), 'ink/wash %.1f'%cr(i,w))
