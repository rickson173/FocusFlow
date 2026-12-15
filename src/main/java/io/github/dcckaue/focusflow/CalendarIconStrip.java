package io.github.dcckaue.focusflow;

import javafx.animation.AnimationTimer;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import java.util.ArrayList;
import java.util.List;

/** A clipped, four-icon viewport with a seamless repeated track and one shared pulse. */
final class CalendarIconStrip extends Pane {
    record Item(String icon, String color) {}
    private static final double SIZE=12, STEP=15, SPEED=12;
    private static final List<CalendarIconStrip> active=new ArrayList<>();
    private static final AnimationTimer pulse=new AnimationTimer(){
        private long last;
        @Override public void handle(long now){
            if(last!=0 && now-last<33_000_000L)return;
            double dt=last==0?0:Math.min(.05,(now-last)/1e9);last=now;
            for(var strip:active)strip.advance(now,dt);
            if(active.isEmpty()){stop();last=0;}
        }
    };
    private final Pane track=new Pane();
    private final Node hoverTarget;
    private final int count;
    private double offset;
    private long lastVisibility;
    private boolean inView;
    CalendarIconStrip(List<Item> items, Node hoverTarget){
        this.hoverTarget=hoverTarget; count=items.size();
        double w=Math.min(count,4)*STEP-3;
        setMinSize(0,SIZE);setPrefSize(w,SIZE);setMaxSize(w,SIZE);
        setMouseTransparent(true);
        Rectangle clip=new Rectangle();clip.widthProperty().bind(widthProperty());clip.heightProperty().bind(heightProperty());setClip(clip);
        track.setManaged(false);getChildren().add(track);
        int copies=count>4?2:1;
        for(int j=0;j<copies;j++)for(int i=0;i<count;i++){
            Item item=items.get(i);Node icon=CategoryIcons.graphic(item.icon(),item.color(),SIZE);
            track.getChildren().add(icon);icon.relocate((j*count+i)*STEP,0);
        }
        if(count>4)sceneProperty().addListener((o,old,scene)->{
            if(scene==null){active.remove(this);offset=0;track.setTranslateX(0);inView=false;lastVisibility=0;if(active.isEmpty())pulse.stop();}
            else if(!active.contains(this)){active.add(this);pulse.start();}
        });
    }
    @Override protected void layoutChildren(){track.resize(count*STEP*(count>4?2:1),SIZE);track.relocate(count<=4?Math.max(0,(getWidth()-(count*STEP-3))/2):0,0);}
    private void advance(long now,double dt){
        if(now-lastVisibility>=150_000_000L){lastVisibility=now;inView=ViewportMotion.visible(this);}
        if(!inView||hoverTarget.isHover()||!MotionSettings.decorative(MotionSettings.Effect.CONTROLS))return;
        offset=(offset+SPEED*dt)%(count*STEP);track.setTranslateX(-offset);
    }
}
