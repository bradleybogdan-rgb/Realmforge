package com.bannerclaim;

/**
 * Reusable pixel-layout primitives for screens that need custom geometry.
 * No fixed vanilla inventory slot grid, menu texture or 320px page required.
 * All coordinates use Minecraft's current GUI-scaled pixel space.
 */
public final class LedgerUiLayout {
    private LedgerUiLayout() {}
    public record Bounds(int x,int y,int width,int height){
        public Bounds inset(int padding){return new Bounds(x+padding,y+padding,Math.max(0,width-padding*2),Math.max(0,height-padding*2));}
        public Bounds move(int dx,int dy){return new Bounds(x+dx,y+dy,width,height);}
        public Bounds size(int w,int h){return new Bounds(x,y,Math.max(0,w),Math.max(0,h));}
        public int right(){return x+width;}
        public int bottom(){return y+height;}
        public boolean contains(Bounds item){return item.x>=x&&item.y>=y&&item.right()<=right()&&item.bottom()<=bottom();}
        public boolean intersects(Bounds b){return x<b.right()&&right()>b.x&&y<b.bottom()&&bottom()>b.y;}
        /** Content inset is separate from the ornamental frame; child widgets use this rectangle. */
        public Bounds content(int horizontal,int vertical){
            return LedgerUiLayout.inset(this,Math.max(0,horizontal),Math.max(0,vertical),
                Math.max(0,horizontal),Math.max(0,vertical));
        }
        public Bounds fitInside(Bounds parent){
            int ww=Math.min(width,parent.width),hh=Math.min(height,parent.height);
            return new Bounds(Math.max(parent.x,Math.min(x,parent.right()-ww)),
                Math.max(parent.y,Math.min(y,parent.bottom()-hh)),ww,hh);
        }
        public Bounds columns(int index,int count,int gap){
            int n=Math.max(1,count),totalGap=Math.max(0,n-1)*Math.max(0,gap);
            int cell=Math.max(0,(width-totalGap)/n);
            return new Bounds(x+index*(cell+gap),y,cell,height);
        }
        public Bounds rows(int index,int count,int gap){
            int n=Math.max(1,count),totalGap=Math.max(0,n-1)*Math.max(0,gap);
            int cell=Math.max(0,(height-totalGap)/n);
            return new Bounds(x,y+index*(cell+gap),width,cell);
        }
    }
    /**
     * Page-aware spread with independent content rectangles. Nothing placed in
     * left() or right() crosses the central binding, even after resizing.
     * The inner margin includes room for the illustrations' gilded border.
     */
    public record BookSpread(Bounds frame,Bounds left,Bounds right,int bindingX,int gutter){
        public Bounds page(boolean onRight){return onRight?right:left;}
        public Bounds cell(boolean onRight,int column,int count,int gap){return page(onRight).columns(column,count,gap);}
    }
    public static BookSpread spread(int x,int y,int width,int height,int topInset,int bottomInset){
        // Book artwork has large gilded corners and an inner printed rule.
        // Use the printed-rule inlay, not the outer parchment, as the usable page.
        int outer=Math.max(32,Math.min(60,width/16));
        int gutter=Math.max(40,Math.min(64,width/15));
        int mid=x+width/2;
        int pageTop=y+Math.max(0,topInset),pageBottom=y+height-Math.max(0,bottomInset);
        int leftEdge=x+outer,rightEdge=x+width-outer;
        Bounds first=new Bounds(leftEdge,pageTop,Math.max(0,mid-gutter/2-leftEdge),Math.max(0,pageBottom-pageTop));
        Bounds second=new Bounds(mid+gutter/2,pageTop,Math.max(0,rightEdge-mid-gutter/2),Math.max(0,pageBottom-pageTop));
        return new BookSpread(new Bounds(x,y,width,height),first,second,mid,gutter);
    }
    /** Decorative panels reserve a border and an interior breathing margin. */
    public static Bounds inlay(Bounds frame){return inset(frame,12,11,12,11);}
    /** A simple parent/child policy: all children must remain inside the frame's inlay. */
    public static Bounds withinInlay(Bounds frame,Bounds child){return child.fitInside(inlay(frame));}
    public static Bounds inset(Bounds bounds,int left,int top,int right,int bottom){
        return new Bounds(bounds.x()+left,bounds.y()+top,
            Math.max(0,bounds.width()-left-right),Math.max(0,bounds.height()-top-bottom));
    }
    /** Place up to four compact action cards in two rows with consistent spacing. */
    public static Bounds card(BookSpread book,int index,int top,int height,int gap){
        Bounds page=book.page(index>=2);
        int row=index%2;
        int rows=2;
        int cell=(Math.max(0,page.height()-Math.max(0,gap)))/rows;
        return new Bounds(page.x(),top+row*(cell+gap),page.width(),Math.min(height,cell));
    }
    public static int fitRows(int available,int rowHeight,int desired){
        return Math.max(1,Math.min(desired,available/Math.max(1,rowHeight)));
    }

    public static Bounds window(int screenWidth,int screenHeight,int desiredWidth,int desiredHeight,int offsetX,int offsetY){
        int w=Math.max(100,Math.min(screenWidth-12,desiredWidth));
        int h=Math.max(100,Math.min(screenHeight-12,desiredHeight));
        int x=LedgerUi.clamp((screenWidth-w)/2+offsetX,6,Math.max(6,screenWidth-w-6));
        int y=LedgerUi.clamp((screenHeight-h)/2+offsetY,6,Math.max(6,screenHeight-h-6));
        return new Bounds(x,y,w,h);
    }
}
