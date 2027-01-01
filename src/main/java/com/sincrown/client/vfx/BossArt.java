package com.sincrown.client.vfx;

import static com.sincrown.client.vfx.VfxTimeline.*;
import static java.lang.Math.*;

/** Boss-only meshes. Warnings never extend past the damage boundary. */
public final class BossArt {
    private BossArt() {}

    public static void coronation(Mesh m,double t,int color,int q,boolean rage) {
        double rise=1-pow(1-t,5), fade=min(1,(1-t)*2.8), r=1.1+2.4*rise;
        int accent=rage?0xb467ff:ice(color), n=12+q*8;
        for(int i=0;i<7;i++) {
            double a=i*TAU/7+rise*1.3, h=rise*(i%2==0?4.7:3.3)+t;
            Point l=polar(a-.29,r*.78,h*.5), b=polar(a+.29,r*.78,h*.5);
            Point tip=polar(a,r,h), foot=polar(a,r*.61,.18);
            m.quad(l,b,tip,tip,rgba(color,.08*fade),rgba(accent,fade));
            m.quad(l,b,foot,foot,rgba(color,.4*fade),rgba(color,0));
            shard(m,tip,.41*fade,a*.15,accent,fade);
            if(q>=2) ribbon(m,n/3,color,.84*fade,a-1.4,1.4,r,.36,h*.52,h*.96,0,-.6);
        }
        arc(m,n,color,fade,0,TAU,r,.56,.16,0);
        if(rage) for(int i=0;i<14;i++) {
            double a=i*TAU/14-3*t, y=rise*(2.7+.55*sin(a*3));
            Point tip=polar(a,r*1.27,y);
            m.quad(polar(a-.19,r,y-.68),polar(a+.19,r,y-.68),tip,tip,
                    rgba(accent,.15*fade),rgba(ice(accent),fade));
            shard(m,tip,.36*fade,a,accent,fade);
        }
        if(q>=2) for(int i=0;i<q*6;i++) {
            double a=i*2.4+t, y=.3+sin(PI*t)*(1+i%6);
            shard(m,polar(a,r*(.84+.38*t),y),.16*fade,a+t*5,accent,fade);
        }
    }

    public static void smash(Mesh m,double age,int windup,double x,double z,int tint,int q) {
        if(age < -windup || age>=9) return;
        double t=max(0,age/9), charge=min(1,1+age/windup), fade=1-t;
        int color=age<0?0xff3826:tint;
        for(int side=0;side<4;side++) {
            boolean alongX=side%2==0;
            double sign=side<2?1:-1, span=alongX?x:z;
            int count=(int)ceil(span*(q==1?.5:1));
            for(int i=0;i<count;i++) {
                double u=span*((2.*i+1)/count-1), w=.88*span/count;
                Point p=alongX?new Point(u,.14,sign*z):new Point(sign*x,.14,u);
                Point a=alongX?p.add(-w,0,0):p.add(0,0,-w);
                Point b=alongX?p.add(w,0,0):p.add(0,0,w);
                double h=.12+.75*charge*charge+sin(PI*t)*(2+.55*cos(i*4));
                double inset=-sign*(1.6-1.4*charge);
                Point tip=alongX?p.add(0,h,inset):p.add(inset,h,0);
                m.quad(a,b,tip,tip,rgba(color,.25*fade),rgba(ice(color),fade));
                if(age>=0 && q>=2) shard(m,tip,.55*fade,i,tint,fade);
            }
        }
    }

    // Signed ticks from contact: a closing set of teeth, then a short upward break.
    public static void strike(Mesh m,double age,int windup,double radius,double axis,double half,int tint,int q) {
        if(age < -windup || age>=9) return;
        double charge=clamp(1+age/windup,0,1), t=max(0,age/9), fade=1-t;
        int n=(int)ceil((16+q*12)*half/PI), count=half==PI?12:7;
        int color=age<0?0xff3826:tint;
        arc(m,n,color,fade*(.48+.48*charge),axis-half,2*half,radius,.18+.42*charge,.12,0);
        for(int i=0;i<count;i++) {
            double a=axis+half*((2.*i+1)/count-1), w=half/count*.61;
            double h=.16+.54*charge*charge+sin(PI*t)*(i%2==0?1.65:.85);
            Point l=polar(a-w,radius,.13), b=polar(a+w,radius,.13);
            Point tip=polar(a,radius*(.74+.22*charge),h);
            m.quad(l,b,tip,tip,rgba(color,.14*fade),rgba(ice(color),fade));
            if(q>=2) {
                Point p=polar(a,radius*(.34+.59*charge),.15);
                m.quad(polar(a-w,radius*.28,.14),polar(a+w,radius*.28,.14),p,p,
                        rgba(color,0),rgba(color,.6*fade));
                if(age>=0) shard(m,tip,.34*fade,a,tint,fade);
            }
        }
        if(age>=0) ribbon(m,n,tint,fade,axis-half,2*half,radius*(.28+.72*t),.65,.18+1.3*t,0,0,1.1);
    }
}
