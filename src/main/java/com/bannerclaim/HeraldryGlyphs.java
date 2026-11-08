package com.bannerclaim;

import java.util.Map;

/** Small transparent heraldic charge stencils, drawn only for visible company
 * banners. No extra entities, textures, chunk tickets or pathfinding work. */
final class HeraldryGlyphs {
    private HeraldryGlyphs(){}
    private static final Map<String,String[]> ICONS=Map.ofEntries(
        Map.entry("lion",new String[]{
            "..##.##..",".#######.","#########","##.###.##",
            "###.#.###",".#######.","..#####..","..##.##..","..##.##.."}),
        Map.entry("tower",new String[]{
            "##.###.##","#########",".#######.","..#####..",
            "..##.##..","..##.##..","..##.##..",".##...##.","#########"}),
        Map.entry("falcon",new String[]{
            "....#....","...###...","#########",".#######.",
            "..#####..","...###...","...###...","..##.##..","..#...#.."}),
        Map.entry("stag",new String[]{
            "#.#...#.#","##.#.#.##",".##.#.##.","..#####..",
            "..#####..","..#.#.#..","..#####..","...###...","...#.#..."}),
        Map.entry("sun",new String[]{
            "#...#...#",".#..#..#.","..#####..","..#####..",
            "#########","..#####..","..#####..",".#..#..#.","#...#...#"}),
        Map.entry("moon",new String[]{
            "..######.","..######.","..###....","..##.....",
            "..##.....","..###....","...#####.","....####.",".....##.."}),
        Map.entry("oak",new String[]{
            "...###...","..#####..",".#######.","#########",
            ".#######.","..#####..","...###...","...###...","..#####.."}),
        Map.entry("sword",new String[]{
            "....#....","...###...","...###...","...###...",
            "....#....","#########","....#....","....#....","...###..."}),
        Map.entry("dragon",new String[]{
            "...###...","...#####.","##.#####.","#######..",
            "...#####.","..#####..",".#####...","..##.##..","..#...###"}),
        Map.entry("crown",new String[]{
            "#...#...#","##..#..##","###.#.###","#########",
            ".#######.",".#######.",".#######.","#########","#########"}),
        Map.entry("wolf",new String[]{
            "#.......#","##.....##","###...###","#########",
            "##.###.##","#########",".##.#.##.","..#####..","...###..."}),
        Map.entry("star",new String[]{
            "....#....","....#....","...###...","#########",
            ".#######.","..#####..","..##.##..",".##...##.","#.......#"})
    );
    static String[] pixels(String device){return ICONS.getOrDefault(device,ICONS.get("star"));}
    static boolean valid(){
        for(String[] rows:ICONS.values()){
            if(rows.length!=9)return false;
            for(String row:rows)if(row.length()!=9 || !row.matches("[.#]{9}"))return false;
        }
        return true;
    }
}
