package dev.freebuff.launcher.auth;
import java.awt.image.BufferedImage;import java.io.*;import java.nio.file.*;import javax.imageio.*;
/** Strict, small PNGs; re-encoding strips ancillary metadata before upload. */
public final class SkinFile {
 public static final int LIMIT=1_048_576;
 private final byte[] png,preview;private final boolean legacy;
 private SkinFile(byte[] png,byte[] preview,boolean legacy){this.png=png;this.preview=preview;this.legacy=legacy;}
 public boolean legacy(){return legacy;}
 public byte[] png(){return png.clone();} public byte[] preview(){return preview.clone();}
 public static SkinFile read(Path file)throws SkinException{try{if(!Files.isRegularFile(file)||Files.size(file)>LIMIT)throw new IOException();try(var in=Files.newInputStream(file)){return decode(in.readNBytes(LIMIT+1));}}catch(Exception ex){throw new SkinException(SkinException.Code.IMAGE);}}
 public static SkinFile decode(byte[] bytes)throws SkinException{
  if(bytes==null||bytes.length>LIMIT||bytes.length<24||bytes[0]!=(byte)137||bytes[1]!=80||bytes[2]!=78||bytes[3]!=71||bytes[4]!=13||bytes[5]!=10||bytes[6]!=26||bytes[7]!=10)throw new SkinException(SkinException.Code.IMAGE);
  try(var input=new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(essential(bytes)))){
   var readers=ImageIO.getImageReaders(input);if(!readers.hasNext())throw new IOException();var reader=readers.next();BufferedImage image;
   try{reader.setInput(input,true,true);int width=reader.getWidth(0),height=reader.getHeight(0);if(width!=64||(height!=64&&height!=32)||!reader.getFormatName().equalsIgnoreCase("png"))throw new IOException();image=reader.read(0);}finally{reader.dispose();}
   var canonical=new BufferedImage(64,image.getHeight(),BufferedImage.TYPE_INT_ARGB);canonical.setRGB(0,0,64,image.getHeight(),image.getRGB(0,0,64,image.getHeight(),null,0,64),0,64);
   var normalized=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);normalized.setRGB(0,0,64,image.getHeight(),canonical.getRGB(0,0,64,image.getHeight(),null,0,64),0,64);
   if(image.getHeight()==32){mirrorLimb(normalized,canonical,0,16,16,48);mirrorLimb(normalized,canonical,40,16,32,48);boolean opaque=true;for(int y=0;y<16;y++)for(int x=32;x<64;x++)if((normalized.getRGB(x,y)>>>24)<128)opaque=false;if(opaque)for(int y=0;y<16;y++)for(int x=32;x<64;x++)normalized.setRGB(x,y,0);}
   opaque(normalized,0,0,32,16);opaque(normalized,0,16,64,32);opaque(normalized,16,48,48,64);
   return new SkinFile(encode(canonical),encode(normalized),image.getHeight()==32);
  }catch(Exception ex){throw new SkinException(SkinException.Code.IMAGE);}
 }
 private static byte[] essential(byte[] bytes)throws IOException{
  var out=new ByteArrayOutputStream();out.write(bytes,0,8);boolean header=false,data=false,end=false;int offset=8;
  while(offset+12<=bytes.length){int length=java.nio.ByteBuffer.wrap(bytes,offset,4).getInt();if(length<0||length>bytes.length-offset-12)throw new IOException();String type=new String(bytes,offset+4,4,java.nio.charset.StandardCharsets.US_ASCII);var crc=new java.util.zip.CRC32();crc.update(bytes,offset+4,length+4);if((int)crc.getValue()!=java.nio.ByteBuffer.wrap(bytes,offset+8+length,4).getInt())throw new IOException();
   if(!header&&!type.equals("IHDR"))throw new IOException();if(type.equals("IHDR")){if(header||length!=13)throw new IOException();header=true;}
   boolean needed=type.equals("IHDR")||type.equals("PLTE")||type.equals("tRNS")||type.equals("IDAT")||type.equals("IEND");if(!needed&&Character.isUpperCase(type.charAt(0)))throw new IOException();if(needed)out.write(bytes,offset,length+12);offset+=length+12;
   if(type.equals("IDAT"))data=true;if(type.equals("IEND")){if(length!=0||offset!=bytes.length)throw new IOException();end=true;break;}
  }
  if(!header||!data||!end)throw new IOException();return out.toByteArray();
 }
 private static byte[] encode(BufferedImage image)throws IOException{var out=new ByteArrayOutputStream();if(!ImageIO.write(image,"png",out))throw new IOException();return out.toByteArray();}
 private static void opaque(BufferedImage image,int x0,int y0,int x1,int y1){for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++)image.setRGB(x,y,image.getRGB(x,y)|0xff000000);}
 private static void mirrorLimb(BufferedImage out,BufferedImage in,int su,int sv,int du,int dv){int[][] rect={{4,4,4,12},{12,4,4,12},{8,4,4,12},{0,4,4,12},{4,0,4,4},{8,0,4,4}};for(int face=0;face<6;face++){int[] d=rect[face],s=rect[face==2?3:face==3?2:face];for(int y=0;y<d[3];y++)for(int x=0;x<d[2];x++)out.setRGB(du+d[0]+x,dv+d[1]+y,in.getRGB(su+s[0]+s[2]-1-x,sv+s[1]+y));}}
 @Override public String toString(){return "Validated Minecraft PNG";}
}
