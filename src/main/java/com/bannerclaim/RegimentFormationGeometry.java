package com.bannerclaim;

/** Pure, allocation-light formation slot geometry. One shared geometry source for
 * server BannerAI, future simulation extensions and client ghost previews. */
final class RegimentFormationGeometry {
    private RegimentFormationGeometry(){}
    record Bounds(double minAcross,double maxAcross,double minDepth,double maxDepth){}
    static double[] slotOffset(String type,int index,int effectiveRow,int columns,int rows,int originalCount){
        int col=index%Math.max(1,columns);
        double across=(col-(columns-1)*.5)*1.4;
        double depth=(effectiveRow-(rows-1)*.5)*1.4;
        switch(type){
            case "column" -> {
                int file=index%2,rank=index/2;
                across=(file-.5)*1.4;
                depth=(rank-(Math.ceil(originalCount/2.0)-1)*.5)*1.4;
            }
            case "wedge" -> {
                // Rank sizes 1,3,5,7,... . If the final rank would be a
                // lone soldier, distribute it into the preceding rear rank.
                // Fifty soldiers become 1/3/5/7/9/11/14, not 1/.../13/1.
                int rank=0,start=0;
                while(start<originalCount){
                    int next=2*rank+1;
                    int remaining=originalCount-start;
                    int count=(remaining>next && remaining-next==1)?remaining:Math.min(next,remaining);
                    if(index<start+count){
                        double stretch=Math.max(.25,Math.min(2.5,columns/Math.max(1.0,Math.ceil(Math.sqrt(originalCount*1.3)))));
                        int ranks=rank+1,filled=start+count;
                        while(filled<originalCount){
                            int proposed=2*ranks+1;
                            int rest=originalCount-filled;
                            filled+=rest>proposed && rest-proposed==1?rest:Math.min(proposed,rest);
                            ranks++;
                        }
                        across=((index-start)-(count-1)*.5)*1.4*stretch;
                        depth=(rank-(ranks-1)*.5)*1.4/Math.sqrt(stretch);
                        break;
                    }
                    start+=count;rank++;
                }
            }
            case "shield_wall","pike_hedge","volley_line" -> depth=(effectiveRow-(rows-1)*.5)*1.2;
            case "loose_order" -> {across*=2;depth*=2;}
            case "battery" -> {
                across=(index/2-1.5)*(columns<=1?4.5:6.0);
                depth=index%2==0?-.7:.7;
            }
            case "split" -> {
                // Two independent, balanced bodies with a usable open lane.
                // No middle-column soldier can accidentally fill the gap.
                int leftCount=(originalCount+1)/2;
                boolean left=index<leftCount;
                int local=left?index:index-leftCount;
                int bodyColumns=Math.max(2,(columns+1)/2);
                int bodyRows=(Math.max(leftCount,originalCount-leftCount)+bodyColumns-1)/bodyColumns;
                double gap=Math.max(3.0,bodyColumns*.5);
                across=((local%bodyColumns)-(bodyColumns-1)*.5)*1.4
                    +(left?-1:1)*(bodyColumns*.7+gap*.5);
                depth=((local/bodyColumns)-(bodyRows-1)*.5)*1.4;
            }
            case "box" -> {
                // Rectangular outward-facing double perimeter. Keeps an
                // open protective center distinct from Schiltron's ellipse.
                int outer=(int)Math.ceil(originalCount*.64);
                boolean outside=index<outer;
                int size=outside?outer:Math.max(1,originalCount-outer);
                int pos=outside?index:index-outer;
                double wide=Math.max(2.8,(columns-1)*.7);
                double deep=Math.max(2.8,outer*1.4/4.0-wide);
                if(!outside){wide*=.62;deep*=.62;}
                double perimeter=4*(wide+deep);
                double distance=(pos+.25*(outside?0:1))*perimeter/size;
                if(distance<2*wide){across=-wide+distance;depth=-deep;}
                else if(distance<2*wide+2*deep){across=wide;depth=-deep+(distance-2*wide);}
                else if(distance<4*wide+2*deep){across=wide-(distance-2*wide-2*deep);depth=deep;}
                else {across=-wide;depth=deep-(distance-4*wide-2*deep);}
            }
            case "schiltron" -> {
                // Two elliptical ranks, distributed around the entire perimeter.
                int outer=(int)Math.ceil(originalCount*.65);
                int count=index<outer?outer:Math.max(1,originalCount-outer);
                int number=index<outer?index:index-outer;
                double angle=(number+.5*(index<outer?0:1))*Math.PI*2/count;
                double stretch=Math.max(.30,Math.min(2.5,columns/Math.max(1.0,Math.ceil(Math.sqrt(originalCount*1.3)))));
                double radius=Math.max(2.8,outer*1.4/(Math.PI*2))*(index<outer?1:.70);
                across=Math.cos(angle)*radius*stretch;
                depth=Math.sin(angle)*radius/Math.sqrt(stretch);
            }
            case "circle" -> {
                int remaining=index,ring=1;
                int capacity=Math.max(8,(int)Math.floor(2*Math.PI*ring));
                while(remaining>=capacity){remaining-=capacity;ring++;capacity=Math.max(8,(int)Math.floor(2*Math.PI*ring));}
                double angle=remaining*2*Math.PI/capacity;
                double radius=ring*1.4;
                across=Math.cos(angle)*radius;depth=Math.sin(angle)*radius;
            }
            default -> { /* square & line: filled rectangular ranks */ }
        }
        return new double[]{across,depth};
    }
    static Bounds bounds(String formation,int columns,int rows,int soldiers){
        if(soldiers>0 && (formation.equals("square")||formation.equals("line")
            ||formation.equals("shield_wall")||formation.equals("pike_hedge")
            ||formation.equals("volley_line")||formation.equals("loose_order"))){
            double across=(columns-1)*.7,depth=(rows-1)*.7;
            if(formation.equals("loose_order")){across*=2;depth*=2;}
            else if(formation.equals("shield_wall")||formation.equals("pike_hedge")||formation.equals("volley_line"))depth=(rows-1)*.6;
            return new Bounds(-across,across,-depth,depth);
        }
        double left=Double.POSITIVE_INFINITY,right=Double.NEGATIVE_INFINITY;
        double front=Double.POSITIVE_INFINITY,back=Double.NEGATIVE_INFINITY;
        for(int i=0;i<soldiers;i++){
            double[] slot=slotOffset(formation,i,i/columns,columns,rows,soldiers);
            left=Math.min(left,slot[0]);right=Math.max(right,slot[0]);
            front=Math.min(front,slot[1]);back=Math.max(back,slot[1]);
        }
        if(soldiers<1)return new Bounds(-.7,.7,-.7,.7);
        return new Bounds(left,right,front,back);
    }
}
