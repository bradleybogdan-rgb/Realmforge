#!/usr/bin/env python3
"""Deterministic geometry regression checks for the Banner Claims inlay layout.
Uses the same arithmetic as LedgerUiLayout.spread and UI widget positioning.
No Minecraft process or world save required. Decorative parent/child overlaps are intentional.
"""
from dataclasses import dataclass

@dataclass(frozen=True)
class Rect:
    x: int; y: int; w: int; h: int
    @property
    def right(self):return self.x+self.w
    @property
    def bottom(self):return self.y+self.h
    def contains(self,other):
        return self.x<=other.x and self.y<=other.y and self.right>=other.right and self.bottom>=other.bottom
    def overlaps(self,other):
        return self.x<other.right and self.right>other.x and self.y<other.bottom and self.bottom>other.y


def pages(x,y,w,h):
    outer=max(32,min(60,w//16));gutter=max(40,min(64,w//15));mid=x+w//2
    l=Rect(x+outer,y+108,mid-gutter//2-(x+outer),h-108-50)
    r=Rect(mid+gutter//2,y+108,x+w-outer-(mid+gutter//2),h-108-50)
    return l,r

def assert_contained(name,parent,items):
    for key,rect in items:
        assert parent.contains(rect),f'{name}: {key} outside the printed book page: {rect} vs {parent}'

def no_sibling_collisions(name,items):
    for a,(an,ar) in enumerate(items):
        for bn,br in items[a+1:]:
            assert not ar.overlaps(br), f'{name}: {an} overlaps {bn}: {ar} / {br}'

for screen_w,screen_h in [(640,420),(768,494),(1024,650),(1280,720)]:
    w=max(320,min(720,screen_w-12));x=(screen_w-w)//2
    l,r=pages(x,10,w,screen_h-18)
    assert not l.overlaps(r)
    gap=8;navwidth=min(150,(min(l.w,r.w)-gap-12)//2)
    left_tabs=[('Lands',Rect(l.x+6,55,navwidth,25)),('Resources',Rect(l.x+6+navwidth+gap,55,navwidth,25))]
    right_tabs=[('Politics',Rect(r.x+6,55,navwidth,25)),('War Council',Rect(r.x+6+navwidth+gap,55,navwidth,25))]
    # Tabs sit above the BookSpread's body top; compare to its horizontal safe rect.
    for page,items in [(l,left_tabs),(r,right_tabs)]:
        for name,tab in items:
            assert page.x<=tab.x<=tab.right<=page.right, (screen_w,name,tab,page)
        no_sibling_collisions('nav',items)
    available=l.w-10;search_w=max(95,available-2*26-2*5-8)
    search=[('search',Rect(l.x+5,128,search_w,19)),
        ('prev',Rect(l.x+5+search_w+5,128,26,19)),
        ('next',Rect(l.x+5+search_w+2*5+26,128,26,19))]
    filters_gap=7;fw=(available-2*filters_gap)//3
    filters=[(str(i),Rect(l.x+5+i*(fw+filters_gap),151,fw,18)) for i in range(3)]
    for name,control in search+filters:
        assert l.x<=control.x and control.right<=l.right,(screen_w,name,control,l)
    no_sibling_collisions('search',search)
    no_sibling_collisions('filter',filters)
    card_available=max(150,screen_h-8-190);card_h=max(76,min(122,(card_available-12)//2))
    for page in (l,r):
        cards=[]
        for row in (0,1):
            top=164+row*(card_h+10)
            card=Rect(page.x,top,page.w,card_h)
            pw=min(108,max(82,page.w//3));tw=max(94,page.w-pw-35)
            button=Rect(page.x+12,top+card_h-35,tw,22)
            mat=Rect(card.right-pw-10,top+13,pw,card_h-25)
            inner=Rect(card.x+12,card.y+11,card.w-24,card.h-22)
            # pictureWithin clamps the image to the inner frame
            mat=Rect(min(max(inner.x,mat.x),inner.right-mat.w),mat.y,mat.w,mat.h)
            assert inner.contains(mat),(screen_w,'art outside card inlay',inner,mat)
            assert inner.contains(button),(screen_w,'button outside card inlay',inner,button)
            assert not button.overlaps(mat),(screen_w,'button touches illustration',button,mat)
            cards.append((str(row),card))
        no_sibling_collisions('politics cards',cards)
    if screen_h>=475:
        panel_top=206;panel_bottom=max(panel_top+72,screen_h-76)
        per_page=max(1,min(7,(panel_bottom-panel_top-24)//20))
        rh=max(20,min(29,(panel_bottom-(panel_top+14)-10)//per_page))
        assert panel_top+14+per_page*rh<=panel_bottom-8,(screen_h,'holdings list exits panel')
    # War Council left-page form + action buttons.
    form=[('holding',Rect(l.x+14,191,l.w-28,20)),('name',Rect(l.x+14,248,l.w-28,20)),('muster',Rect(l.x+14,296,l.w-28,24))]
    assert_contained('war form',Rect(l.x,150,l.w,220),form)
    no_sibling_collisions('war form',form)
    ag=4; aw=r.w-24; widths=[max(45,aw*21//100),max(40,aw*18//100),max(40,aw*18//100)]
    widths.append(aw-sum(widths)-3*ag)
    actions=[];xx=r.x+12
    for i,bw in enumerate(widths):
        actions.append((str(i),Rect(xx,216,bw,18)));xx+=bw+ag
    assert_contained('company row',Rect(r.x,190,r.w,74),actions)
    no_sibling_collisions('company actions',actions)
    assert all(wi>=30 for wi in widths),('company action too narrow',widths)

# Workshop has independent state tabs, an image preview, and a save footer.
for ww,hh in [(600,430),(756,482),(900,600)]:
    outer=max(32,min(60,ww//16));gutter=max(40,min(64,ww//15));mid=ww//2
    lp=Rect(outer,118,mid-gutter//2-outer,hh-118-42)
    rp=Rect(mid+gutter//2,118,ww-outer-(mid+gutter//2),hh-118-42)
    tab_gap=7;navmargin=13;tabw=(lp.w-2*navmargin-tab_gap)//2
    tabs=[('left1',Rect(lp.x+navmargin,89,tabw,20)),('left2',Rect(lp.x+navmargin+tabw+tab_gap,89,tabw,20)),('right',Rect(rp.x+navmargin,89,rp.w-2*navmargin,20))]
    no_sibling_collisions('workshop tabs',tabs)
    for _,tab in tabs:
        target=lp if tab.x<rp.x else rp
        assert target.x<=tab.x and tab.right<=target.right
    form=Rect(lp.x+7,145,lp.w-14,20)
    assert lp.contains(form)
    art_h=min(205,max(96,hh-294));art=Rect(rp.x+8,142,rp.w-16,art_h)
    assert rp.contains(art)
    footer=hh-73; gap=8;save_width=(lp.w-gap)//2
    save=[('draft',Rect(lp.x,footer,save_width,22)),('finalize',Rect(lp.x+save_width+gap,footer,save_width,22))]
    assert_contained('workshop saves',lp,save)
    no_sibling_collisions('workshop saves',save)
    assert not art.overlaps(save[0][1])
    back=Rect(lp.x+12,10,min(104,lp.w//3),22)
    reload=Rect(rp.right-87,10,76,22)
    headerx=lp.x+min(104,lp.w//3)+28
    headerright=rp.right-105
    header=Rect(headerx,6,max(90,headerright-headerx),32)
    assert not back.overlaps(header),(ww,'Workshop title overlaps back button',back,header)
    assert not reload.overlaps(header),(ww,'Workshop title overlaps reload',reload,header)
    # Unit fields shrink spacing to 28px, leaving the lower inlay and save bar clear.
    step=max(19,min(25,(hh-240)//8))
    stride=max(22,min(step+3,(hh-80-168-20)//7))
    last_unit=Rect(rp.x+7,168+7*stride,rp.w-14,20)
    assert last_unit.bottom<=hh-80,(ww,hh,'equipment enters footer trim',last_unit)

print('PASS: printed-book safe areas, tabs, forms, side-by-side illustrated cards, list rows and save controls')
