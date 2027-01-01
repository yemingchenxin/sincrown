package com.sincrown.client.vfx;

import static com.sincrown.client.vfx.VfxTimeline.*;
import static java.lang.Math.*;
import static com.sincrown.client.vfx.PathArt.*;

/** Finite, deterministic cast choreography. All layers share the combat additive pass. */
final class Apotheosis {
    private Apotheosis() {}

    static void draw(Mesh m, Emblem style, double t, int color, int q, double opacity, double radius) {
        double charge=min(1,t/.16), u=max(0,(t-.16)/.84);
        double burst=1-pow(1-u,6), fade=opacity*min(1,(1-t)*2.4);
        double r=radius*(.16+.46*(1-charge)*(1-charge)+.84*burst);
        double flash=exp(-pow((t-.21)*12,2));
        // Preserve crystal facets during the short interval where the rings overlap.
        fade*=1-.27*flash;
        int n=16+q*10;
        int accent=switch(style) {
            case MIRROR -> 0x95ffef; case SUN -> 0xff9030; case ROSE -> 0xff8ad8;
            case ORBIT -> 0x80deff; case RUPTURE -> 0xff9627; case WINGS -> 0xffdc81;
            case MAW -> 0xff712b; default -> color;
        };
        arc(m,n,color,fade,0,TAU,r,.21+.62*flash,.10,0);
        if(q>1) {
            arc(m,n,accent,fade*.72,0,TAU,r*.84,.12,.15,0);
            for(int i=0;i<12;i++) {
                double a=TAU*i/12-t;
                arc(m,n/6,color,fade*.7,a,.45,r*.76,.28,.09,0);
                m.quad(polar(a,r*1.06,.12),polar(a+.035,r*.92,.12),polar(a,r*.61,.12),
                        polar(a-.035,r*.92,.12),rgba(ice(color),fade),rgba(color,.24*fade));
            }
        }
        if(t<.16) {
            for(int i=0;i<7;i++) ribbon(m,n/2,color,fade,TAU*i/7+charge*2,1.7,r*1.36,.29,
                    .7+charge,.98,.64,.2);
            return;
        }
        double scale=.23+.77*burst, h=scale*min(1,(1-t)*3);
        if (flash>.012) {
            // Hollow column leaves the caster's eye position clear.
            for(int i=0;i<16;i++) {
                double a=i*TAU/16;
                double top=(3.6+1.75*cos(i*PI))*flash;
                m.quad(polar(a,1.26,.12),polar(a+.38,1.26,.12),polar(a+.38,1.9,top),polar(a,1.9,top),
                        rgba(color,fade*flash*.65),rgba(accent,0));
            }
            arc(m,n,ice(color),flash*fade,0,TAU,r*1.24,.45,.4,0);
        }
        if(q>1) {
            for(int i=0;i<8;i++) {
                double a=TAU*i/8-u;
                glow(m,polar(a,r*.92,.27),.48+flash*.46,color,fade*(.36+.32*flash));
            }
        }
        // The clock arrests the surrounding orbits, then winds them back.
        double motion=style==Emblem.ORBIT ? min(.26,u)-max(0,u-.53)*1.6 : u;
        signature(m,style,motion,color,accent,q,fade,r,h);
        domain(m,style,u,color,accent,q,fade*min(1,u*7),r,h);
        if(q>1) sparks(m,style==Emblem.ORBIT ? motion+.22 : u,color,accent,q,fade,style==Emblem.MAW);
    }

    // Crossed radial gradients keep the hot core soft without a framebuffer pass.
    static void glow(Mesh m,Point p,double radius,int color,double alpha) {
        for(int i=0;i<12;i++) {
            double a=i*TAU/12, b=(i+1)*TAU/12;
            double x=radius*cos(a), y=radius*sin(a), xx=radius*cos(b), yy=radius*sin(b);
            m.quad(p,p,p.add(x,y,0),p.add(xx,yy,0),rgba(color,alpha*.55),rgba(color,0));
            m.quad(p,p,p.add(0,y,x),p.add(0,yy,xx),rgba(color,alpha*.55),rgba(color,0));
        }
    }

    private static void sparks(Mesh m,double u,int color,int accent,int q,double fade,boolean reverse) {
        for(int i=0;i<q*13;i++) {
            double a=i*2.399963, delay=((i*17)%23)*.005;
            double v=(u-delay)/(.62+.09*(i%4));
            if(v<=0 || v>=1) continue;
            double alpha=fade*min(1,(1-v)*4);
            double reach=2.2+3.7*abs(sin(i*13.71)), peak=.4+2.8*abs(cos(i*9.81));
            Point p=flight(a,v,reach,peak,reverse);
            int tint=i%3==0?accent:color;
            Point tail=flight(a,max(0,v-.115),reach,peak,reverse);
            streak(m,p,tail,.036,tint,alpha);
            shard(m,p,.06+.085*(i%3),a+v*6,tint,alpha);
        }
    }

    private static Point flight(double a,double v,double reach,double peak,boolean reverse) {
        double travel=reverse?1-v:v;
        return polar(a+v*.57,.75+reach*travel*(2-travel),.27+4*peak*v*(1-v));
    }

    private static void streak(Mesh m,Point head,Point tail,double w,int color,double alpha) {
        m.quad(head.add(-w,0,0),head.add(w,0,0),tail,tail,rgba(ice(color),alpha),rgba(color,0));
        m.quad(head.add(0,-w,0),head.add(0,w,0),tail,tail,rgba(color,alpha),rgba(color,0));
    }
    private static void signature(Mesh m,Emblem style,double u,int color,int accent,int q,double alpha,double r,double h) {
        int n=16+q*10;
        switch(style) {
            case MIRROR -> {
                for(int i=0;i<9;i++) {
                    double a=i*TAU/9+u*1.75, y=1.85+.38*sin(3*a);
                    Point top=polar(a,r*.91,h*(y+1.52)), bottom=polar(a,r*.61,h*(y-1.27));
                    Point left=polar(a-.19,r*.72,y*h), right=polar(a+.19,r*.72,y*h);
                    Point center=polar(a,r*.77,y*h);
                    m.quad(top,left,bottom,center,rgba(accent,.8*alpha),rgba(color,.13*alpha));
                    m.quad(top,right,bottom,center,rgba(color,.28*alpha),rgba(accent,.54*alpha));
                    streak(m,top,left,.09,accent,alpha);
                    streak(m,bottom,right,.07,color,alpha);
                    shard(m,center,.21,.35,color,alpha);
                }
                for(int i=0;i<3;i++) ribbon(m,n,color,alpha,TAU*i/3-u*5,2.6,r*.98,.35,1.45*h,1.8*h,.14,-.65);
            }
            case WINGS -> {
                for(int side=-1;side<=1;side+=2) for(int i=0;i<10;i++) {
                    double k=i/9., curl=sin(PI*k);
                    Point root=new Point(side*(.32+.8*k),(.65+1.45*k)*h,-1);
                    Point tip=new Point(side*(1.65+3.42*k+.92*curl)*h,(.18+4.72*k+.4*sin(u*6))*h,-1.6-k);
                    Point bend=new Point(side*(1.12+1.86*k)*h,(.35+2.25*k)*h,-1.5-k);
                    m.quad(root,bend,tip,bend.add(0,.32*h,.18),rgba(color,.055*alpha),rgba(i%2==0?accent:color,.34*alpha));
                    streak(m,tip,bend,.045,accent,alpha*.65);
                    shard(m,tip,.13,side*.6,color,alpha);
                }
                arc(m,n,accent,alpha,0,TAU,1.65,.22,3.64*h,0);
                arc(m,n,color,alpha,0,TAU,1.38,.095,3.64*h,0);
            }
            case ROSE -> {
                for(int layer=0;layer<2;layer++) for(int i=0;i<9;i++) {
                    double a=i*TAU/9+(layer==0?u:-u)+layer*.35;
                    Point previous=null,other=null;
                    for(int j=0;j<=q+4;j++) {
                        double k=j/(q+4.), spread=.38*sin(PI*k), y=h*(.12+(1.8+layer*1.85)*k*k);
                        double rad=r*(.12+.81*(1-.32*layer)*sin(k*1.95));
                        Point l=polar(a-spread,rad,y), b=polar(a+spread,rad,y);
                        if(j>0) m.quad(previous,other,b,l,rgba(color,alpha*(.08+.22*k)),rgba(accent,alpha*.58*k*k));
                        previous=l;other=b;
                    }
                    shard(m,previous,.19,a,accent,alpha);
                }
            }
            case ORBIT -> {
                for(int i=0;i<3;i++) {
                    double a=TAU*i/3+u*1.6;
                    Point last=null;
                    for(int j=0;j<=n;j++) {
                        double b=TAU*j/n+u*4;
                        Point p=polar(a,r*.92*cos(b),h*(2.1+1.92*sin(b))).add(-sin(b)*cos(a)*1.8,0,sin(b)*sin(a)*1.8);
                        if(last!=null) m.quad(last,p,p.add(0,.095,0),last.add(0,.095,0),rgba(accent,alpha),rgba(color,.14*alpha));
                        if(j==0 || j==n/2) shard(m,p,.46,b,accent,alpha);
                        last=p;
                    }
                }
            }
            case MAW -> {
                for(int i=0;i<5;i++) ribbon(m,n,color,alpha,i*TAU/5+u*7,4.6,r,.45,1.18*h,1.96*h,.78,-.52);
                for(int i=0;i<19;i++) {
                    double a=i*TAU/19-u*3;
                    Point tip=polar(a+.18,r*.37,1.23*h);
                    m.quad(polar(a-.14,r*.67,.3),polar(a+.14,r*.67,.3),tip,tip,rgba(color,.1*alpha),rgba(accent,alpha));
                }
            }
            case SUN -> {
                arc(m,n,color,alpha,0,TAU,r*.62,.26,h*2.86,0);
                for(int i=0;i<16;i++) {
                    double a=i*TAU/16-u, top=h*(i%2==0?4.28:3.24);
                    Point apex=polar(a,r*.62,top);
                    m.quad(polar(a-.14,r*.62,.1),polar(a+.14,r*.62,.1),apex,apex,rgba(accent,.1*alpha),rgba(color,.9*alpha));
                    shard(m,apex,.38,0,color,alpha);
                    streak(m,apex,polar(a,r*.62,.1),.08,accent,alpha);
                }
            }
            case RUPTURE -> {
                for(int i=0;i<11;i++) {
                    double a=i*TAU/11;
                    Point last=polar(a,.34,.12);
                    for(int j=1;j<=7;j++) {
                        Point next=polar(a+.14*sin(i*7+j*4),r*j/6.,.14);
                        m.quad(last,next,next.add(.12,0,.08),last.add(.12,0,.08),rgba(accent,alpha),rgba(color,alpha*.43));
                        last=next;
                    }
                    double high=(2.4+2.1*abs(sin(i*3.9)))*h;
                    Point tip=polar(a,r*1.13,high);
                    m.quad(polar(a-.12,r*.65,.09),polar(a+.12,r*.65,.09),tip,tip,rgba(color,alpha*.86),rgba(accent,0));
                    streak(m,polar(a,r*.71,.12),tip,.27,accent,alpha);
                }
            }
            default -> { }
        }
    }
    private static void domain(Mesh m,Emblem style,double u,int c,int accent,int q,double f,double r,double h) {
        switch(style) {
            case MIRROR -> {
                // Eyelids and a fractured reflection on each rotating pane.
                for(int i=0;i<9;i++) {
                    double a=i*TAU/9+u*1.75, y=(1.85+.38*sin(3*a))*h;
                    Point eye=polar(a,r*.77,y);
                    double blink=.32*h*(1-.93*pow(cos(PI*(u*2+.08*i)),24));
                    for(int side=-1;side<=1;side+=2) {
                        Point prev=null;
                        for(int j=0;j<=8;j++) {
                            double x=j*.25-1;
                            Point p=polar(a+.16*x,r*.77,y+side*blink*(1-x*x));
                            if(prev!=null) thread(m,prev,p,.039,accent,f);
                            prev=p;
                        }
                        Point joint=polar(a+.064*side,r*.83,y+.53*h*side);
                        thread(m,eye,joint,.026,c,f);
                        thread(m,joint,polar(a-.03*side,r*.86,y+1.18*h*side),.025,accent,f);
                    }
                    shard(m,eye,blink*.92,.13*sin(a),0xffffff,f);
                    if(q>1) for(int k=1;k<=2;k++) {
                        double b=a-k*.105;
                        thread(m,polar(b,r*.91,y+1.52*h),polar(b-.19,r*.72,y),.06,c,f*.46/k);
                        thread(m,polar(b-.19,r*.72,y),polar(b,r*.61,y-1.27*h),.06,c,f*.46/k);
                    }
                }
            }
            case RUPTURE -> {
                for(int i=0;i<11;i++) {
                    double a=i*TAU/11;
                    for(int j=2;j<=6;j+=2) {
                        Point root=polar(a+.14*sin(i*7+j*4),r*j/6.,.14);
                        Point split=polar(a-.18,r*(j-.4)/6.,.12);
                        thread(m,root,split,.09,accent,f);
                        thread(m,split,polar(a-.24,r*(j+.5)/6.,.12),.045,c,f);
                    }
                    for(int k=0;k<q+1;k++) {
                        double t=(u*2.6+i*.37+k*.28)%1, b=a+.11*sin(7*t+i), d=r*(.54+.12*k);
                        Point flame=polar(b,d,.16+h*t*(1.4+.9*sin(i*8)));
                        Point tip=polar(b+.07*sin(9*t),d+.25,flame.y()+h*(1-t)*1.4);
                        m.quad(flame.add(-.14,0,-.09),flame.add(.14,0,.09),tip,tip,
                                rgba(k%2==0?0xff2608:0xff951d,f*sin(PI*t)),rgba(0xbb0026,0));
                    }
                }
            }
            case SUN -> {
                // Alternating links span the rotating streams of molten gold.
                for(int k=0;k<3;k++) {
                    double a=k*TAU/3-u*3;
                    ribbon(m,22,c,f*.77,a,2.06,r*.98,.49,h*1.6,2.6*h,.39,-.7);
                    for(int j=0;j<16;j++) {
                        double t=j/15.;
                        Point link=polar(a+2.06*t,r*.98*(1-.39*t),h*(.3+2.6*t));
                        loop(m,link,.265,j%2==0?.35:1.23,accent,f,10);
                    }
                }
                for(int i=0;i<12*q;i++) {
                    double t=(i*.317+u*1.4)%1, a=i*2.4-u*8;
                    Point p=polar(a,r*(.57+.48*t),h*(.26+t*4.1));
                    double tilt=1.3*sin(i+u*12), gain=f*sin(PI*t);
                    loop(m,p,.21,tilt,c,gain,12);
                    shard(m,p,.135,0,0xffe373,gain);
                }
            }
            case ROSE -> {
                for(int i=0;i<9;i++) {
                    double a=TAU*i/9+u;
                    Point last=null;
                    for(int j=0;j<=20;j++) {
                        double t=j/20.;
                        Point p=polar(a+1.396*t,r*.83,h*(1.88-.84*sin(PI*t)+.12*sin(10*t+5*u)));
                        if(last!=null) thread(m,last,p,.03,0xff839e,f);
                        if(j%4==2) {
                            Point thorn=p.add(.18*sin(a),.32,.18*cos(a));
                            m.quad(last,p,thorn,thorn,rgba(0xc11c58,.25*f),rgba(0xffbdbf,f));
                        }
                        last=p;
                    }
                }
                for(int i=0;i<q*16;i++) {
                    double t=(i*.273+u)%1, a=i*2.4+u*3, w=.16*cos(i+u*13);
                    Point p=polar(a,r*(.48+.65*t),h*(.4+3.6*(1-t)+.3*sin(a*4)));
                    Point tip=p.add(.06,-.2,.09);
                    for(int side=-1;side<=1;side+=2)
                        m.quad(p,p.add(w*side,.09,.08),p.add(w*side,.0,.13),tip,
                                rgba(0xffbfd0,f*sin(PI*t)),rgba(0xd61652,.45*f*sin(PI*t)));
                }
            }
            case ORBIT -> {
                double time=min(.26,u)-max(0,u-.53)*1.6;
                double dial=.68*r, y=.23;
                for(int i=0;i<60;i++) {
                    double a=TAU*i/60;
                    thread(m,polar(a,dial,y),polar(a,dial*(i%5==0?.83:.94),y),i%5==0?.082:.034,c,f);
                }
                for(int hand=1;hand<=2;hand++) {
                    double a=hand==1?time*12:time*2+1.8;
                    thread(m,polar(a,.18,y),polar(a,dial*(hand==1?.91:.62),y),.1,accent,f);
                }
                for(int i=0;i<8;i++) {
                    double a=i*TAU/8-time, phase=cos(a+time);
                    Point center=polar(a,r*.88,(2.6+.5*sin(a*3))*h);
                    Point prev=null,inner=null;
                    for(int j=0;j<=16;j++) {
                        double b=j*PI/16, x=.39*sin(b), dy=.39*cos(b);
                        Point p=center.add(x,dy,0), edge=center.add(phase*x,dy,0);
                        if(j>0) m.quad(prev,p,edge,inner,rgba(0xfff4ff,f),rgba(c,f*.56));
                        prev=p;inner=edge;
                    }
                    loop(m,center,.41,0,c,f*.56,20);
                }
            }
            case MAW -> {
                for(int i=0;i<17;i++) {
                    double a=i*TAU/17+u*3, bite=.65+.35*cos(10*u);
                    Point tip=polar(a-.12,r*.45,(1.36+.68*bite)*h);
                    Point edge=polar(a,r*.66,3.1*h);
                    m.quad(polar(a-.14,r*.68,3.24*h),edge,tip,tip,rgba(c,.25*f),rgba(0xffde9a,f));
                    m.quad(edge,polar(a+.14,r*.68,3.24*h),tip,tip,rgba(0xb34216,.16*f),rgba(c,.74*f));
                }
                for(int i=0;i<q*10;i++) {
                    double t=(u*1.6+i*.317)%1, a=i*2.4+t*t*6, size=.19*(1-t), gain=f*sin(t*PI);
                    Point p=polar(a,r*(1.21-t),.36+h*(1.1*t+sin(PI*t)*1.9));
                    Point l=p.add(-size,0,0), b=p.add(0,-size,0), right=p.add(size,0,0), top=p.add(0,size,0);
                    m.quad(l,b,right,top,rgba(0xffbe63,gain),rgba(c,.22*gain));
                    m.quad(l,top,top.add(0,0,size),l.add(0,0,size),rgba(c,gain),rgba(0x70240a,.22*gain));
                    streak(m,p,polar(a-.35,r*(1.32-t),p.y()+.1),size*.54,c,gain);
                }
            }
            case WINGS -> {
                double sky=3.64*h+3.2*pow(1-u,5);
                for(int i=0;i<12;i++) {
                    double a=TAU*i/12+u*.46;
                    Point tip=polar(a,1.89,sky+(i%2==0?1.18:.65)*h);
                    m.quad(polar(a-.25,1.62,sky),polar(a+.25,1.62,sky),tip,tip,
                            rgba(accent,.37*f),rgba(c,f));
                    shard(m,tip,.14,0,accent,f);
                    double beam=max(0,1-abs(u-.34-.08*(i%3))*3.8);
                    Point high=polar(a,r*.76,7.1), foot=polar(a,r*.76,7-6.88*min(1,beam*2.5));
                    streak(m,foot,high,.13,c,f*beam);
                    m.quad(polar(a-.21,r*.92,7),polar(a+.21,r*.92,7),foot,foot,
                            rgba(c,f*.27),rgba(accent,0));
                    if(beam>.4) glow(m,foot,.63,accent,f*beam);
                }
                arc(m,36,c,f,0,TAU,1.66,.15,sky,0);
            }
            default -> { }
        }
    }
}
