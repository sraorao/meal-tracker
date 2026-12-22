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
 'rose':('#FADCE4','#5A1A30','#A63D60','#FFFFFF','#FEF6F8'),
}
dark={
 'peach':('#4A2F25','#FFDCCB','#FFB596','#4A1A05','#1E1714'),
 'mint':('#21402F','#C8EED9','#8ED6AE','#0A3420','#131B16'),
 'lavender':('#352D4E','#E4DBFB','#C6B6F7','#2A1A5A','#18161E'),
 'sky':('#22374A','#CFE4F7','#9DC9EE','#0D3150','#13181E'),
 'butter':('#433819','#F8E8B6','#E5C76B','#3A2C00','#1B1912'),
 'rose':('#4A2631','#FBD9E2','#F2A9BD','#4D1127','#1E1518'),
}
for mode,p in (('light',light),('dark',dark)):
    for n,(c,i,a,oa,w) in p.items():
        print(mode,n,'ink/cont %.1f'%cr(i,c),'onAcc/acc %.1f'%cr(oa,a),'acc/cont %.1f'%cr(a,c),'acc/wash %.1f'%cr(a,w), 'ink/wash %.1f'%cr(i,w))

# UI refresh (0.1.18-0.1.22): newer pairings. Text needs 4.5:1, marks 3:1 (marks that fall short
# are always named in text beside them).
extra = [
    ('Log button text (light: mint container on mint ink)', '#D3F0E0', '#11432C', 4.5),
    ('Log button text (dark: mint container on mint ink)', '#21402F', '#C8EED9', 4.5),
    ('Macro bar protein on white tile', '#257DE0', '#FFFFFF', 3.0),
    ('Macro bar carbs on white tile (named beside it)', '#F47230', '#FFFFFF', 3.0),
    ('Macro bar fat on white tile', '#6650AE', '#FFFFFF', 3.0),
    ('Confidence dot "Sure" on mint card', '#2E7D4F', '#D3F0E0', 3.0),
    ('Confidence dot "Fairly sure" on mint card', '#946F00', '#D3F0E0', 3.0),
    ('Confidence dot "A guess" on mint card', '#C0521F', '#D3F0E0', 3.0),
    ('Waist gauge marker (sky ink) on white ring', '#15395A', '#FFFFFF', 3.0),
]
print()
for name, a, b, need in extra:
    r = cr(a, b)
    print('%-62s %.1f  %s' % (name, r, 'ok' if r >= need else 'below %.1f: label beside it' % need))
