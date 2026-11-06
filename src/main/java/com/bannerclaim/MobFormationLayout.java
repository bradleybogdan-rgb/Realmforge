package com.bannerclaim;

/** Deterministic layout for recruited vanilla mobs in HYW-style formations.
 * No Minecraft dependency: layout math can be audited outside a running game.
 * The server derives all slots and never trusts per-unit client coordinates.
 */
final class MobFormationLayout {
    record Slot(double right, double back) {}
    private MobFormationLayout() {}
    static String normalize(String raw) {
        if(raw==null)return "tight";
        return switch(raw.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "none", "tight", "loose", "line", "line_loose", "circle", "wedge", "dragged" -> raw.trim().toLowerCase(java.util.Locale.ROOT);
            default -> "tight";
        };
    }
    static Slot slot(String shape,int index,int count,double step) {
        count=Math.max(1,count);
        step=Math.max(2.0,step);
        return switch(normalize(shape)) {
            case "none" -> new Slot(0,0);
            case "line", "line_loose", "dragged" -> new Slot((index-(count-1)*0.5)*step,0);
            case "circle" -> {
                double radius=Math.max(step,step*count/(Math.PI*2.0));
                double angle=Math.PI*2.0*index/count;
                yield new Slot(Math.sin(angle)*radius,Math.cos(angle)*radius);
            }
            case "wedge" -> {
                if(index==0)yield new Slot(0,0);
                int row=(index+1)/2;
                int side=index%2==1?-1:1;
                yield new Slot(side*row*step,row*step);
            }
            default -> {
                int columns=Math.max(1,(int)Math.ceil(Math.sqrt(count)));
                int col=index%columns,row=index/columns;
                yield new Slot((col-(columns-1)*0.5)*step,row*step);
            }
        };
    }
    static double[] rotate(Slot slot,double degrees) {
        double yaw=Math.toRadians(degrees);
        // Minecraft 0 degrees points south (+Z). Positive right points east (+X).
        return new double[]{slot.right()*Math.cos(yaw)+slot.back()*Math.sin(yaw),
                            slot.right()*Math.sin(yaw)-slot.back()*Math.cos(yaw)};
    }
}
