package io.github.dcckaue.focusflow;

/** Pixel-perfect 17x17 artwork, independent of JavaFX for deterministic tests. */
final class PixelClockArt {
    static final int SIZE=17;
    enum Theme { CLASSIC, SNOW, FIRE, COSMIC }
    private final int[] pixels=new int[SIZE*SIZE];
    private void p(int x,int y,int color){
        if(x<0||x>=SIZE||y<0||y>=SIZE)throw new IllegalArgumentException("Pixel outside clock: "+x+","+y);
        pixels[y*SIZE+x]=0xff000000|color;
    }
    private void line(int x,int y,int ex,int ey,int c){
        int dx=Math.abs(ex-x),sx=x<ex?1:-1,dy=-Math.abs(ey-y),sy=y<ey?1:-1,err=dx+dy;
        while(true){p(x,y,c);if(x==ex&&y==ey)return;int e=2*err;if(e>=dy){err+=dy;x+=sx;}if(e<=dx){err+=dx;y+=sy;}}
    }
    private void star(int x,int y,int c,boolean cross){p(x,y,c);if(cross){p(x-1,y,c);p(x+1,y,c);p(x,y-1,c);p(x,y+1,c);}}
    static int[] frame(Theme theme,int tick,boolean moving){return new PixelClockArt().draw(theme,Math.floorMod(tick,96),moving);}
    private int[] draw(Theme theme,int t,boolean moving){
        if(!moving)t=0;
        int bob=moving && (t%48>=42 && t%48<46)?-1:0;
        int cx=8, cy=9+bob;
        int outline=switch(theme){case CLASSIC->0xffffff;case SNOW->0xe3faff;case FIRE->0xffe1a6;case COSMIC->0xece8ff;};
        int shade=switch(theme){case CLASSIC->0xd9ccff;case SNOW->0x8ed8f8;case FIRE->0xffa451;case COSMIC->0xb9a3ff;};
        int ink=switch(theme){case CLASSIC->0xffffff;case SNOW->0xffffff;case FIRE->0xfff1cb;case COSMIC->0xffffff;};
        // Distinct decorations behind the clock, kept away from the hands.
        switch(theme){
            case SNOW -> {
                star(2,3+(t/6)%4,0xbcecff,t%16<8);
                star(14,9+(t/8)%5,0xe8fbff,t%18<9);
                p(12,2+(t/5)%3,0x8ed8f8);
            }
            case FIRE -> {
                for(int i=0;i<3;i++){
                    int y=14-Math.floorMod(t/3+i*4,12),x=i==0?1:i==1?15:2;
                    p(x,y,i==1?0xffce75:0xff9a42);
                    if((t+i)%7<3&&y<15)p(x,y+1,0xff6438);
                }
            }
            case COSMIC -> {
                int[][] orbit={{8,1},{12,2},{15,5},{15,10},{13,14},{8,16},{3,14},{1,10},{1,5},{4,2}};
                int i=(t/5)%orbit.length;
                p(orbit[i][0],orbit[i][1],0xffe5ab);
                int j=(i+5)%orbit.length;p(orbit[j][0],orbit[j][1],0xccc1ff);
                star(2,2,0xe4d8ff,t%16<5);
                star(14,14,0xd3c0ff,t%20<7);
            }
            case CLASSIC -> {if(moving&&t%48>=40){p(2,5,0xe1d4ff);p(14,5,0xe1d4ff);}}
        }
        // Stopwatch silhouette, 11 pixels across with stepped edges and a crown.
        int[] left={6,5,4,3,3,3,3,3,4,5,6};
        int[] right={10,11,12,13,13,13,13,13,12,11,10};
        for(int r=0;r<left.length;r++){
            int y=4+r+bob;
            if(r==0||r==10)line(left[r],y,right[r],y,r==10?shade:outline);
            else{
                int l=left[r],rr=right[r];
                p(l,y,r>6?shade:outline);p(rr,y,r>5?shade:outline);
                if(left[r]<left[r-1])p(l+1,y,outline);
                if(right[r]>right[r-1])p(rr-1,y,outline);
            }
        }
        line(7,1+bob,9,1+bob,outline);p(8,2+bob,shade);p(8,3+bob,outline);
        // Rotating second hand and fixed minute hand (decorative, not session time).
        int[][] ends={{8,5},{10,6},{11,7},{12,9},{11,11},{10,12},{8,13},{6,12},{5,11},{4,9},{5,7},{6,6}};
        int[] end=ends[(t/4)%ends.length];
        line(cx,cy,6,cy-2,shade);
        line(cx,cy,end[0],end[1]+bob,ink);p(cx,cy,outline);
        if(theme==Theme.SNOW){p(5,4+bob,0xc9efff);p(4,5+bob,0xe8fbff);p(6,4+bob,0xf5fcff);}
        if(theme==Theme.FIRE){
            // A tiny dancing flame on the outside of the lower-right rim.
            p(14,12,0xff7a38);p(14,13,0xffb74e);p(14,14,0xffda82);
            p(15,13,0xff8b35);p(15,14,0xffa451);
            p(14+(t/4)%2,11,0xffcf72);
        }
        return pixels;
    }
}
