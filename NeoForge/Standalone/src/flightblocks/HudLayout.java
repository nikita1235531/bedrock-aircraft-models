package flightblocks;

/** Design coordinates are independent of the Minecraft chat/inventory scale. */
record HudLayout(int width,int height,int slots) {
    static HudLayout of(int w,int h,int slots){
        int height=Math.clamp((int)Math.round(540.0*h/Math.max(h,w*9./16)),400,540);
        int width=Math.round((float)w*height/h);
        // Keep the banks apart on portrait windows without stretching the rings.
        if(width<540)return new HudLayout(540,Math.round(540f*h/w),slots);
        return new HudLayout(width,height,slots);
    }
    int side(){return Math.min(120,width/5);}
    int mapX(){return 12;}
    int mapY(){return 16;}
    int dialRadius(){return Math.min(49,width/12);}
    int stripX(){return width-150;}
    int stripY(){return height-16-21*(slots+2);}
    // Separate baselines above the stores list, independent of screen scale.
    int controlsY(){return stripY()-12;}
    int coordinatesY(){return controlsY()-12;}
    int navigationY(){return coordinatesY()-12;}
    int contactY(){return navigationY()-12;}
    int bayY(){return contactY()-12;}
    static float fitStrip(int pixels,float scale){
        return Math.min(scale,130f/Math.max(1,pixels));
    }
    int compassHalf(){return Math.min(110,width/2-mapX()-side()-14);}
    int telemetryWidth(){return width-2*Math.max(155,2*dialRadius()+20);}
    static int pixel(double offset,int side,int radius){
        return (int)Math.round(offset*side/(2.0*radius));
    }
    record Point(float x,float y){}
    record Segment(Point start,Point end){}
    // Clip the projected route together so off-screen pins keep their bearing.
    static Segment clip(double x,double y,double tx,double ty,double extent){
        double dx=tx-x,dy=ty-y;
        double enter=0,exit=1;
        if(dx==0){
            if(Math.abs(x)>extent)return null;
        }else{
            double a=(-extent-x)/dx,b=(extent-x)/dx;
            enter=Math.max(enter,Math.min(a,b));
            exit=Math.min(exit,Math.max(a,b));
        }
        if(dy==0){
            if(Math.abs(y)>extent)return null;
        }else{
            double a=(-extent-y)/dy,b=(extent-y)/dy;
            enter=Math.max(enter,Math.min(a,b));
            exit=Math.min(exit,Math.max(a,b));
        }
        if(enter>exit)return null;
        return new Segment(new Point((float)(x+enter*dx),(float)(y+enter*dy)),
                           new Point((float)(x+exit*dx),(float)(y+exit*dy)));
    }
    static Point within(double x,double y,double radius){
        double scale=radius/Math.max(radius,Math.hypot(x,y));
        return new Point((float)(x*scale),(float)(y*scale));
    }
    // Right and forward in aircraft coordinates, or east and north in north-up mode.
    static Point radar(double x,double z,double yaw,boolean north){
        if(north)return new Point((float)x,(float)z);
        double a=Math.toRadians(yaw),c=Math.cos(a),s=Math.sin(a);
        return new Point((float)(-x*c-z*s),(float)(x*s-z*c));
    }
}
