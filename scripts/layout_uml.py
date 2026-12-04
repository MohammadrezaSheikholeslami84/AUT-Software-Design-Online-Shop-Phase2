#!/usr/bin/env python3
"""Fixed-layout UML views for the three dense report figures.
The matching DOT files retain the logical graph; this module provides the
print-oriented SVG layout with repeated classifier views and activity connectors.
"""
from pathlib import Path
from html import escape

OUT=Path(__file__).resolve().parents[1]/'docs/diagrams'
C='#315775'; INK='#172e43'; LIGHT='#f0f5fa'; PALE='#f9fbfd'; GRAY='#587086'
class SVG:
    def __init__(self,w,h):
        self.w=w; self.h=h; self.parts=[f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">',f'''<defs>
<marker id="arrow" markerWidth="9" markerHeight="8" refX="8" refY="4" orient="auto" markerUnits="userSpaceOnUse"><path d="M0,0 L8,4 L0,8 Z" fill="{C}"/></marker>
<marker id="open" markerWidth="11" markerHeight="10" refX="10" refY="5" orient="auto" markerUnits="userSpaceOnUse"><path d="M0,0 L10,5 L0,10" fill="none" stroke="{C}" stroke-width="1.5"/></marker>
<marker id="triangle" markerWidth="14" markerHeight="14" refX="13" refY="7" orient="auto" markerUnits="userSpaceOnUse"><path d="M1,1 L13,7 L1,13 Z" fill="white" stroke="{C}" stroke-width="1.5"/></marker>
<marker id="diamond" markerWidth="16" markerHeight="12" refX="1" refY="6" orient="auto" markerUnits="userSpaceOnUse"><path d="M1,6 L8,1 L15,6 L8,11 Z" fill="{C}" stroke="{C}"/></marker>
</defs><rect width="100%" height="100%" fill="white"/>''']
    def rect(self,x,y,w,h,fill=LIGHT,stroke=C,rx=0,sw=1.3):
        self.parts.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}"/>')
    def text(self,x,y,t,size=17,anchor='middle',weight='normal',fill=INK):
        self.parts.append(f'<text x="{x}" y="{y}" font-family="DejaVu Sans, sans-serif" font-size="{size}" text-anchor="{anchor}" font-weight="{weight}" fill="{fill}">{escape(t)}</text>')
    def lines(self,x,y,ls,size=17,step=None,weight='normal'):
        if isinstance(ls,str): ls=ls.split('\n')
        step=step or size*1.12
        for i,t in enumerate(ls): self.text(x,y+(i-(len(ls)-1)/2)*step+size*.34,t,size,weight=weight)
    def panel(self,x,y,w,h,title):
        self.rect(x,y,w,h,PALE,'#d1dce4',8,1)
        self.text(x+15,y+25,title,17,'start','bold',GRAY)
    def path(self,pts,kind='assoc',label=None,lab=None,ms=None,me=None):
        d='M'+' L'.join(f'{x},{y}' for x,y in pts)
        dash=' stroke-dasharray="6 4"' if kind in ('dep','real','exception') else ''
        end={'nav':'open','dep':'open','real':'triangle','flow':'arrow','exception':'arrow'}.get(kind)
        st=' marker-start="url(#diamond)"' if kind=='comp' else ''
        en=f' marker-end="url(#{end})"' if end else ''
        self.parts.append(f'<path d="{d}" fill="none" stroke="{C}" stroke-width="1.5" stroke-linejoin="round"{dash}{st}{en}/>')
        if label and lab: self.text(*lab,label,15)
        if ms: self.text(ms[0],ms[1],ms[2],14)
        if me: self.text(me[0],me[1],me[2],14)
    def cls(self,x,y,w,h,name,st=None,size=18):
        self.rect(x-w/2,y-h/2,w,h)
        if st: self.text(x,y-7,'«'+st+'»',14,fill=GRAY); self.text(x,y+15,name,size,weight='bold')
        else: self.lines(x,y,name,size,weight='normal')
    def action(self,x,y,w,h,label,size=17):
        self.rect(x-w/2,y-h/2,w,h,LIGHT,C,10); self.lines(x,y,label,size)
    def diamond(self,x,y,w,h,label,size=16):
        self.parts.append(f'<path d="M{x},{y-h/2} L{x+w/2},{y} L{x},{y+h/2} L{x-w/2},{y} Z" fill="{LIGHT}" stroke="{C}" stroke-width="1.4"/>'); self.lines(x,y,label,size)
    def circle(self,x,y,kind='start',label=''):
        if kind=='start': self.parts.append(f'<circle cx="{x}" cy="{y}" r="8" fill="{INK}"/>')
        elif kind=='end': self.parts.append(f'<circle cx="{x}" cy="{y}" r="11" fill="white" stroke="{C}" stroke-width="1.4"/><circle cx="{x}" cy="{y}" r="7.5" fill="{INK}"/>')
        else: self.parts.append(f'<circle cx="{x}" cy="{y}" r="13" fill="white" stroke="{C}" stroke-width="1.5"/>'); self.text(x,y+5,label,15,weight='bold')
    def save(self,name):
        (OUT/(name+'.svg')).write_text('\n'.join(self.parts+['</svg>']),encoding='utf-8')

def commerce():
    s=SVG(1320,685)
    s.panel(5,5,650,430,'A  ·  Cart, order and payment')
    s.panel(665,5,650,430,'B  ·  Catalog, stock and feedback')
    s.panel(5,445,1310,235,'C  ·  Monetary value dependencies')
    # Each labeled association and multiplicity is retained from the logical DOT.
    s.path([(240,100),(375,100)],'comp','lines',(307,91),(254,122,'1'),(355,122,'1..*'))
    s.path([(155,130),(155,205)],label='orderId',lab=(105,173),ms=(173,148,'1'),me=(178,198,'0..*'))
    s.path([(470,130),(470,205)],label='productId',lab=(525,172),ms=(493,147,'0..*'),me=(488,198,'1'))
    s.path([(240,350),(375,350)],'comp','lines',(307,341),(254,372,'1'),(355,372,'0..*'))
    s.path([(470,320),(470,265)],label='productId',lab=(525,295),ms=(493,311,'0..*'),me=(488,283,'1'))
    for x,y,w,n,st in [(155,100,170,'Order','entity'),(470,100,190,'OrderLine','value object'),(155,235,205,'PaymentAttempt','entity'),(470,235,170,'Product','entity'),(155,350,170,'ShoppingCart','entity'),(470,350,190,'CartLine','value object')]: s.cls(x,y,w,60,n,st)
    s.path([(875,100),(960,100)],label='categoryId',lab=(918,88),ms=(886,120,'1'),me=(940,120,'0..*'))
    s.path([(1045,130),(1045,205)],label='productId',lab=(1098,171),ms=(1062,148,'1'),me=(1070,197,'0..*'))
    s.path([(980,130),(805,205)],label='productId',lab=(875,150),ms=(960,145,'1'),me=(805,190,'0..*'))
    s.path([(1110,130),(1230,205)],label='productId',lab=(1195,149),ms=(1136,145,'1'),me=(1240,190,'0..*'))
    s.path([(981,350),(805,265)],label='authorId',lab=(865,321),ms=(963,327,'1'),me=(805,291,'0..*'))
    s.path([(1109,350),(1230,265)],label='customerId',lab=(1202,323),ms=(1123,327,'1'),me=(1231,291,'0..*'))
    for x,y,w,n,st in [(790,100,170,'Category','entity'),(1045,100,170,'Product','entity'),(805,235,165,'Review','entity'),(1045,235,210,'InventoryChange','record'),(1230,235,145,'Rating','record'),(1045,380,170,'User','entity')]: s.cls(x,y,w,60,n,st)
    sources=[(135,'Product','price'),(390,'CartLine','unitPrice'),(660,'OrderLine','unitPrice'),(930,'Order','amount'),(1185,'PaymentAttempt','requestedAmount')]
    for x,n,l in sources:
        end=660+(x-660)*.15
        s.path([(x,533),(x,570),(end,596),(end,608)],'dep',l,(x+(62 if x<1000 else -75),555))
        s.cls(x,506,200 if n=='PaymentAttempt' else 165,54,n,'value object' if 'Line' in n else 'entity',17)
    s.cls(660,638,190,60,'Money','value object')
    s.text(1300,665,'Repeated classifiers denote the same class.',13,'end',fill=GRAY)
    s.save('class-domain-commerce')

def services():
    s=SVG(1320,875)
    s.panel(5,5,1310,230,'A  ·  Composition and entry point')
    s.panel(5,245,540,480,'B  ·  Identity and recovery')
    s.panel(555,245,760,480,'C  ·  Commerce services')
    s.path([(175,80),(270,80)],'dep','creates',(222,68))
    s.path([(105,60),(105,43),(660,43),(660,60)],'dep','creates',(380,38))
    s.path([(420,80),(565,80)],'dep','wires via',(495,69))
    xs=[86,250,414,578,742,906,1070,1234]
    names=['AccountService','CatalogService','CartService','OrderService','InventoryService','PaymentService','ReviewService','«interface»\nPaymentGateway']
    for i,(x,n) in enumerate(zip(xs,names)):
        sx=588+i*20
        s.path([(sx,101),(sx,124),(x,154),(x,174)],'nav')
        s.text(x+11,168,'1',13)
        s.cls(x,195,152,42,n,size=15.5)
    s.cls(105,80,140,42,'Main',size=17); s.cls(345,80,150,42,'ConsoleApp',size=17); s.cls(660,80,190,42,'StoreApplication',size=17)
    # Each row is a small dependency view. Orthogonal routes end at individual classifiers.
    def row(y,src,targets,area):
        left=area=='identity'; sc=82 if left else 636; sw=140 if left else 145
        n=len(targets); centers=([273,435] if n==2 else [342] if n==1 else [225,353,480]) if left else ([913] if n==1 else [838,1115] if n==2 else [793,1002,1210] if n==3 else [796,942,1088,1234])
        tw=(116 if n==3 else 150 if n==2 else 175) if left else (135 if n==4 else 170 if n==3 else 175)
        for cx,(name,kind) in zip(centers,targets):
            if n==1:
                s.path([(sc+sw/2,y),(cx-tw/2,y)],kind)
            elif n==2 and cx==centers[0]:
                s.path([(sc+sw/2,y),(cx-tw/2,y)],kind)
            elif n==2:
                s.path([(sc+sw/2-14,y-20),(sc+sw/2-14,y-27),(cx,y-27),(cx,y-18)],kind)
            else:
                s.path([(sc+sw/2,y),(sc+sw/2+10,y),(sc+sw/2+10,y-25),(cx,y-25),(cx,y-18)],kind)
            s.cls(cx,y,tw,36,name,size=15)
        s.cls(sc,y,sw,40,src,size=15)
    row(310,'AccountService',[('RecoveryService','nav'),('AccessControl','nav')],'identity')
    row(380,'AccountService',[('ContactDirectory','dep'),('«interface»\nPasswordHasher','nav')],'identity')
    row(450,'RecoveryService',[('AccessControl','nav'),('ContactDirectory','dep')],'identity')
    row(520,'RecoveryService',[('«interface»\nPasswordHasher','nav')],'identity')
    row(590,'Pbkdf2Password\nHasher',[('«interface»\nPasswordHasher','real')],'identity')
    s.text(20,645,'Repeated boxes refer to the same classifier.',15,'start',fill=GRAY)
    s.text(20,667,'Dashed open arrow: dependency.',15,'start',fill=GRAY)
    s.text(20,689,'Dashed hollow triangle: realization.',15,'start',fill=GRAY)
    s.text(20,711,'Solid open arrow: navigable association.',15,'start',fill=GRAY)
    rr=[('CatalogService',[('AccessControl','nav'),('ProductSorter','nav')]),('CartService',[('AccessControl','nav'),('CatalogService','nav')]),('OrderService',[('AccessControl','nav'),('CartService','nav'),('CatalogService','nav'),('InventoryService','nav')]),('InventoryService',[('AccessControl','nav'),('CatalogService','nav')]),('ReviewService',[('AccessControl','nav'),('CatalogService','nav')]),('PaymentService',[('OrderService','nav'),('InventoryService','nav'),('«interface»\nPaymentGateway','nav')]),('Simulated\nPaymentGateway',[('«interface»\nPaymentGateway','real')])]
    for i,(src,tg) in enumerate(rr): row(302+i*64,src,tg,'commerce')
    s.panel(5,735,1310,135,'D  ·  Terminal menu wiring')
    s.cls(660,776,155,32,'ConsoleApp',size=15)
    menus=['GuestMenu','CustomerMenu','AdminMenu','AccountMenu',
           'CatalogMenu','CartMenu','OrderMenu','PaymentMenu']
    for i,name in enumerate(menus):
        target=90+i*163
        s.path([(590+i*20,792),(590+i*20,802),(target,818),(target,827)],'dep')
        s.cls(target,844,146,34,name,size=15)
    s.save('class-services')

def payment():
    s = SVG(1500, 787)
    s.panel(5, 76, 740, 706, 'A  ·  Payment request')
    s.panel(755, 76, 740, 706, 'B  ·  Payment verification')
    s.circle(750, 11)
    s.path([(750, 19), (750, 24)], 'flow')
    s.diamond(750, 44, 230, 40, 'Payment action?')
    s.path([(635, 44), (460, 44), (460, 109)], 'flow', '[request]', (548, 37))
    s.path([(865, 44), (1110, 44), (1110, 109)], 'flow', '[refresh]', (980, 37))

    # Request errors meet the rollback path only after the gateway call starts.
    x = 460
    s.path([(x, 151), (x, 163)], 'flow')
    s.path([(300, 130), (125, 130), (125, 159)], 'exception', '[invalid order]', (211, 121))
    s.circle(125, 172, 'connector', 'E')
    s.path([(x, 213), (x, 226)], 'flow', '[no]', (482, 222))
    s.path([(590, 188), (722, 188), (722, 560), (615, 560)], 'flow', '[yes]', (649, 180))
    s.path([(x, 276), (x, 293)], 'flow', '[no]', (482, 287))
    s.path([(580, 251), (660, 251), (660, 348), (471, 348)], 'flow', '[yes]', (620, 243))
    s.path([(x, 329), (x, 340)], 'flow')
    s.path([(330, 311), (125, 311), (125, 248)], 'exception', '[cannot reserve]', (211, 302))
    s.circle(125, 235, 'connector', 'E')
    s.diamond(x, 348, 22, 16, '')
    s.path([(x, 356), (x, 366)], 'flow')
    s.path([(x, 402), (x, 420)], 'flow')
    s.path([(304, 384), (149, 384), (149, 468)], 'exception', '[request fails]', (220, 375))
    s.path([(320, 445), (254, 445), (254, 468)], 'flow', '[yes]', (281, 437))
    s.path([(x, 470), (x, 488)], 'flow', '[no]', (482, 481))
    s.path([(154, 528), (154, 550)], 'exception')
    s.circle(154, 563, 'connector', 'E')
    s.path([(x, 530), (x, 538)], 'flow')
    s.path([(x, 582), (x, 600)], 'flow')
    s.path([(337, 625), (272, 625), (272, 652)], 'flow', '[no]', (295, 615))
    s.circle(272, 663, 'end')
    s.path([(x, 650), (x, 668)], 'flow', '[approve / decline]', (545, 662))
    s.path([(x, 714), (x, 735)], 'flow')
    s.circle(x, 748, 'connector', 'V')

    s.action(x, 130, 320, 42, 'requestPayment(): validate\norder ownership and status', 16)
    s.diamond(x, 188, 260, 50, 'Pending attempt exists?', 16)
    s.diamond(x, 251, 240, 50, 'Stock reserved?', 16)
    s.action(x, 311, 260, 36, 'inventory.reserve(order)', 16)
    s.action(x, 384, 312, 36, 'gateway.request(orderId, amount)', 16)
    s.diamond(x, 445, 280, 50, 'Reference already used?', 16)
    s.action(154, 498, 258, 60, 'Release stock only if reserved\nby this request; rethrow error', 15)
    s.action(x, 509, 310, 42, 'Create and save PENDING attempt', 16)
    s.action(x, 560, 310, 44, 'Display reference and amount', 16)
    s.diamond(x, 625, 246, 50, 'Simulate settlement?', 16)
    s.action(x, 691, 340, 46, 'simulateSettlement(reference,\napproved)', 16)

    # Incomplete approval takes an error path before any settlement updates.
    x = 1110
    s.path([(1280, 130), (1435, 130), (1435, 152)], 'exception', '[invalid]', (1363, 121))
    s.circle(1435, 165, 'connector', 'E')
    s.path([(x, 151), (x, 164)], 'flow')
    s.circle(835, 172, 'connector', 'V')
    s.path([(848, 172), (1099, 172)], 'flow')
    s.diamond(x, 172, 22, 16, '')
    s.path([(x, 180), (x, 187)], 'flow')
    s.path([(x, 229), (x, 242)], 'flow')
    s.path([(1240, 267), (1460, 267), (1460, 377)], 'flow', '[yes]', (1365, 258))
    s.path([(x, 292), (x, 306)], 'flow', '[no]', (1132, 303))
    s.path([(x, 342), (x, 360)], 'flow')
    s.path([(1207, 385), (1449, 385)], 'flow', '[no]', (1315, 375))
    s.diamond(1460, 385, 22, 16, '')
    s.path([(1460, 393), (1460, 697), (1271, 697)], 'flow')
    s.path([(x, 410), (x, 425)], 'flow', '[yes]', (1132, 421))
    s.path([(946, 455), (850, 455), (850, 478)], 'flow', '[yes]', (905, 446))
    s.path([(x, 485), (x, 510)], 'flow', '[no]', (1132, 501))
    s.path([(850, 542), (850, 557)], 'exception')
    s.circle(850, 570, 'connector', 'E')
    s.path([(x, 578), (x, 591), (975, 591), (975, 605)], 'flow', '[no]', (1030, 586))
    s.path([(x, 578), (x, 591), (1280, 591), (1280, 605)], 'flow', '[yes]', (1210, 586))
    s.path([(844, 636), (791, 636), (791, 660)], 'exception')
    s.circle(791, 673, 'connector', 'E')
    s.text(791, 625, '[error]', 12, 'start')
    s.path([(975, 667), (975, 697), (1099, 697)], 'flow')
    s.path([(1280, 667), (1280, 678), (1260, 678), (1260, 689)], 'flow')
    s.diamond(1260, 697, 22, 16, '')
    s.path([(1249, 697), (1121, 697)], 'flow')
    s.diamond(x, 697, 22, 16, '')
    s.path([(x, 705), (x, 714)], 'flow')
    s.path([(x, 750), (x, 760)], 'flow')
    s.circle(x, 771, 'end')

    s.action(x, 130, 340, 42, 'refreshMyPayment(): validate\norder ownership and reference', 16)
    s.action(x, 208, 340, 42, 'verifyGatewayResult(reference)\nFind existing attempt', 16)
    s.diamond(x, 267, 260, 50, 'Already terminal?', 16)
    s.action(x, 324, 260, 36, 'gateway.verify(reference)', 16)
    s.diamond(x, 385, 194, 50, 'Settled?', 16)
    s.diamond(x, 455, 328, 60, 'Approved without a\nverified amount?', 15)
    s.action(850, 510, 166, 64, 'Reject approval; keep\nattempt PENDING and\npreserve reservation', 14)
    s.diamond(x, 544, 350, 68, 'Approved, both amounts match,\norder pending and reserved?', 15)
    s.action(975, 636, 262, 62, 'inventory.release(order,\nFAILED_PAYMENT_RELEASE)\npayment.finish(FAILED)', 14)
    s.action(1280, 636, 238, 62, 'order.markPaid()\npayment.finish(SUCCEEDED)', 15)
    s.action(x, 732, 318, 36, 'Return and display PaymentView', 16)
    s.text(20, 765, 'E: show error and return to menu     V: continue to verification', 13, 'start', fill=GRAY)
    s.save('activity-payment')


if __name__=='__main__':
    commerce(); services(); payment()
