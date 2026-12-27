import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** Original pixel landscape for the catalog, rendered offline. */
public class Preview {
    public static void main(String[] args) throws Exception {
        Random rng=new Random(9351);
        BufferedImage frame=new BufferedImage(480,270,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=frame.createGraphics();
        g.setPaint(new LinearGradientPaint(0,0,0,217,new float[]{0,.46f,.74f,1},
            new Color[]{new Color(0x081834),new Color(0x324a87),new Color(0xf68871),new Color(0xffda9d)}));
        g.fillRect(0,0,480,270);
        for(int i=0;i<360;i++){
            int x=rng.nextInt(480),y=rng.nextInt(153);
            g.setColor(new Color(255,246,216,rng.nextInt(190)+50));
            g.fillRect(x,y,1,1);
            if(i%26==0){g.fillRect(x-1,y,3,1);g.fillRect(x,y-1,1,3);}
        }
        g.translate(281,85);g.rotate(-0.32);
        g.setColor(new Color(0xffdb9d));g.drawOval(-100,-16,200,32);
        g.setPaint(new GradientPaint(0,-52,new Color(0xffecbd),0,53,new Color(0xe2566d)));
        g.fillOval(-53,-53,106,106);
        g.setClip(new java.awt.geom.Ellipse2D.Double(-53,-53,106,106));
        for(int i=0;i<32;i++){
            g.setColor(new Color(255,245,202,rng.nextInt(58)));
            g.fillRect(-63,rng.nextInt(104)-52,126,rng.nextInt(5)+1);
        }
        g.setClip(null);
        for(int r=80;r<107;r++){
            g.setColor(new Color(255,240,201,r%7==1?30:180));
            g.drawArc(-r,-r/6,2*r,r/3,180,180);
        }
        g.rotate(0.32);g.translate(-281,-85);
        for(int i=0;i<4;i++){
            g.setColor(new Color(new int[]{0x89618a,0x43466f,0x173653,0x0b1b33}[i]));
            for(int x=0;x<480;x+=3){
                double a=x+i*65;
                int y=(int)(153+27*i+21*Math.sin(a*.026)+11*Math.cos(.047*a)+4*Math.cos(.16*a));
                if(i>=2)y+=(int)(20-0.24*Math.abs(x-240));
                g.fillRect(x,y,3,270-y);
                if(i>=2 && rng.nextDouble()<.32){
                    int h=7+rng.nextInt(10+i*3)+(int)(Math.abs(x-240)*.1);
                    for(int k=0;k<h;k+=3)g.fillRect(x-k/5,y-h+k,k/5*2+1,4);
                }
            }
        }
        g.dispose();
        BufferedImage image=new BufferedImage(1440,810,BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas=image.createGraphics();
        canvas.drawImage(frame,0,0,1440,810,null);canvas.dispose();
        ImageIO.write(image,"jpg",new File(args[0]));
    }
}
