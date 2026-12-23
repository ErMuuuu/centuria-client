package dev.freebuff.runtime;
/** Responsive game-GUI coordinates; independent of framebuffer/GUI scale. */
final class SkinStudioLayout {
 final int left,top,width,height,previewX,previewY,previewW,previewH,x,y,contentW,footer;
 SkinStudioLayout(int sw,int sh){width=Math.max(0,Math.min(600,sw-20));height=Math.max(0,Math.min(356,sh-20));left=(sw-width)/2;top=(sh-height)/2;previewX=left+12;previewY=top+45;previewW=Math.min(172,Math.max(80,(width-36)*2/5));previewH=Math.max(32,height-111);x=previewX+previewW+12;y=previewY;contentW=Math.max(24,left+width-12-x);footer=top+height-31;}
}
