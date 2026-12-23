package dev.freebuff.runtime;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.CRC32;
import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Bounded Minecraft PNGs. Re-encoding removes ancillary/private metadata. */
final class SkinImage {
 static final int LIMIT=1048576;
 private final byte[] png;
 final BufferedImage preview;
 final boolean legacy;
 private SkinImage(byte[] png,BufferedImage preview,boolean legacy){this.png=png;this.preview=preview;this.legacy=legacy;}
 byte[] png(){return png.clone();}
 static SkinImage read(Path path)throws IOException{
  if(!Files.isRegularFile(path)||Files.size(path)>LIMIT)throw new IOException("Invalid skin PNG");
  try(InputStream in=Files.newInputStream(path)){return decode(bounded(in,LIMIT));}
 }
 static byte[] bounded(InputStream in,int limit)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
  while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Response too large");out.write(b,0,n);}return out.toByteArray();
 }
 static SkinImage decode(byte[] data)throws IOException{
  if(data==null||data.length<24||data.length>LIMIT)throw new IOException("Invalid skin PNG");
  byte[] signature={(byte)137,80,78,71,13,10,26,10};for(int i=0;i<8;i++)if(data[i]!=signature[i])throw new IOException("Invalid skin PNG");
  try(MemoryCacheImageInputStream in=new MemoryCacheImageInputStream(new ByteArrayInputStream(essential(data)))){
   java.util.Iterator<ImageReader> readers=ImageIO.getImageReaders(in);if(!readers.hasNext())throw new IOException("Invalid skin PNG");ImageReader reader=readers.next();BufferedImage image;
   try{reader.setInput(in,true,true);int w=reader.getWidth(0),h=reader.getHeight(0);if(w!=64||(h!=32&&h!=64)||!reader.getFormatName().equalsIgnoreCase("png"))throw new IOException("Invalid skin dimensions");image=reader.read(0);}finally{reader.dispose();}
   BufferedImage canonical=new BufferedImage(64,image.getHeight(),BufferedImage.TYPE_INT_ARGB);canonical.setRGB(0,0,64,image.getHeight(),image.getRGB(0,0,64,image.getHeight(),null,0,64),0,64);
   BufferedImage preview=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);preview.setRGB(0,0,64,image.getHeight(),image.getRGB(0,0,64,image.getHeight(),null,0,64),0,64);
   if(image.getHeight()==32){mirror(preview,canonical,0,16,16,48);mirror(preview,canonical,40,16,32,48);boolean opaque=true;for(int y=0;y<16;y++)for(int x=32;x<64;x++)if((preview.getRGB(x,y)>>>24)<128)opaque=false;if(opaque)for(int y=0;y<16;y++)for(int x=32;x<64;x++)preview.setRGB(x,y,0);}
   opaque(preview,0,0,32,16);opaque(preview,0,16,64,32);opaque(preview,16,48,48,64);
   ByteArrayOutputStream out=new ByteArrayOutputStream();if(!ImageIO.write(canonical,"png",out))throw new IOException("PNG encoder unavailable");return new SkinImage(out.toByteArray(),preview,image.getHeight()==32);
  }catch(RuntimeException invalid){throw new IOException("Invalid skin PNG");}
 }
 private static byte[] essential(byte[] bytes)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(bytes,0,8);boolean header=false,data=false,end=false;int offset=8;
  while(offset+12<=bytes.length){int n=ByteBuffer.wrap(bytes,offset,4).getInt();if(n<0||n>bytes.length-offset-12)throw new IOException("Invalid PNG chunk");String type=new String(bytes,offset+4,4,StandardCharsets.US_ASCII);CRC32 crc=new CRC32();crc.update(bytes,offset+4,n+4);if((int)crc.getValue()!=ByteBuffer.wrap(bytes,offset+8+n,4).getInt())throw new IOException("Invalid PNG checksum");
   if(!header&&!type.equals("IHDR"))throw new IOException("Missing PNG header");if(type.equals("IHDR")){if(header||n!=13)throw new IOException("Invalid PNG header");header=true;}
   boolean needed=type.equals("IHDR")||type.equals("PLTE")||type.equals("tRNS")||type.equals("IDAT")||type.equals("IEND");if(!needed&&Character.isUpperCase(type.charAt(0)))throw new IOException("Unknown PNG chunk");if(needed)out.write(bytes,offset,n+12);offset+=n+12;if(type.equals("IDAT"))data=true;if(type.equals("IEND")){if(n!=0||offset!=bytes.length)throw new IOException("Invalid PNG end");end=true;break;}
  }if(!header||!data||!end)throw new IOException("Incomplete PNG");return out.toByteArray();
 }
 private static void opaque(BufferedImage im,int x0,int y0,int x1,int y1){for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++)im.setRGB(x,y,im.getRGB(x,y)|0xff000000);}
 private static void mirror(BufferedImage out,BufferedImage in,int su,int sv,int du,int dv){int[][] rect={{4,4,4,12},{12,4,4,12},{8,4,4,12},{0,4,4,12},{4,0,4,4},{8,0,4,4}};for(int face=0;face<6;face++){int[] d=rect[face],s=rect[face==2?3:face==3?2:face];for(int y=0;y<d[3];y++)for(int x=0;x<d[2];x++)out.setRGB(du+d[0]+x,dv+d[1]+y,in.getRGB(su+s[0]+s[2]-1-x,sv+s[1]+y));}}
 public String toString(){return "Validated Minecraft skin PNG";}
}
