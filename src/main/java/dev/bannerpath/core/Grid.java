package dev.bannerpath.core;

/** Immutable terrain snapshot. Never call live world APIs from route workers. */
public final class Grid {
    public record Pos(int x, int y, int z) { public Pos plus(int dx, int dy, int dz) { return new Pos(x+dx,y+dy,z+dz); } }
    private final int ox,oy,oz,sx,sy,sz;
    private final byte[] cells; // 0 solid/unsafe, 1 traversable feet position
    public Grid(int ox,int oy,int oz,int sx,int sy,int sz,byte[] cells) {
        if(sx<=0||sy<=0||sz<=0||((long)sx*sy*sz)>Integer.MAX_VALUE||cells.length!=sx*sy*sz) throw new IllegalArgumentException("invalid grid size");
        this.ox=ox;this.oy=oy;this.oz=oz;this.sx=sx;this.sy=sy;this.sz=sz;this.cells=cells.clone();
    }
    public boolean contains(Pos p){return p.x()>=ox&&p.x()<ox+sx&&p.y()>=oy&&p.y()<oy+sy&&p.z()>=oz&&p.z()<oz+sz;}
    public boolean open(Pos p){return contains(p)&&cells[index(p)]==1;}
    private int index(Pos p){return ((p.y()-oy)*sz+(p.z()-oz))*sx+(p.x()-ox);}
    public int volume(){return cells.length;}
}
