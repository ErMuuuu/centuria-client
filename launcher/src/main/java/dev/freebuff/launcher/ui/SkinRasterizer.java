package dev.freebuff.launcher.ui;
import java.util.Arrays;
/** Same model/UV rasterization as the interactive preview, with no scene or render loop. */
final class SkinRasterizer {
    private static final double BASE_SCALE = 6.8;
    private static final double CAMERA_DIST = 90;
    private static final double DRAG_SPEED = 0.011;

    /**
     * One body part: box size, base UV origin, overlay UV origin, pivot,
     * cube-center offset from the pivot, limb-swing sign (0 = static) and
     * constant arm splay.
     */
    private record Part(double w, double h, double d, int u, int v, int ou, int ov,
                        double px, double py, double pz,
                        double cx, double cy, double cz,
                        double swingSign, double splay) {
    }

    /** Overlay cubes grow by this many pixels on every side (hat fit). */
    private static final double OVERLAY_INFLATE = 0.5;

    // Vanilla player model proportions, z-centered. Pivots: neck y=24,
    // shoulders (±6,24), hips (±2,12). UVs follow the 64x64 layout:
    // right arm (40,16)/sleeve (40,32), LEFT ARM (32,48)/sleeve (48,16),
    // right leg (0,16)/pants (0,32), LEFT LEG (16,48)/pants (0,48).
    // (The left-limb base regions live in the bottom half of the sheet —
    // reusing the right-limb regions paints the wrong texture on that
    // side, e.g. the body suit stretched over the left leg.)
    private static final Part[] PARTS = {
            new Part(8, 8, 8, 0, 0, 32, 0, 0, 24, 0, 0, 4, 0, 0, 0),           // head
            new Part(8, 12, 4, 16, 16, 16, 32, 0, 18, 0, 0, 0, 0, 0, 0),       // body
            new Part(4, 12, 4, 40, 16, 40, 32, -6, 24, 0, 0, -6, 0, -1, -0.07), // right arm
            new Part(4, 12, 4, 32, 48, 48, 48, 6, 24, 0, 0, -6, 0, 1, 0.07),   // left arm
            new Part(4, 12, 4, 0, 16, 0, 32, -2, 12, 0, 0, -6, 0, 1, 0),       // right leg
            new Part(4, 12, 4, 16, 48, 0, 48, 2, 12, 0, 0, -6, 0, -1, 0),      // left leg
    };

    /**
     * Corner loops per face over the local corner order 0..7 where bit0=x,
     * bit1=y, bit2=z (0 = −x/−y/−z). Each loop is TL,TR,BR,BL as seen from
     * outside the cube — matched one-to-one with the UV corners so side
     * faces wrap continuously and the front face is never mirrored.
     */
    private static final int[][] FACE_LOOP = {
            {6, 7, 5, 4}, // 0: front (+z) — TL(−x,+y,+z), never mirrored
            {3, 2, 0, 1}, // 1: back (−z)
            {7, 3, 1, 5}, // 2: right side (+x)
            {2, 6, 4, 0}, // 3: left side (−x)
            {2, 3, 7, 6}, // 4: top (+y) — v runs back(−z) → front(+z)
            {0, 1, 5, 4}, // 5: bottom (−y)
    };

    /** UV corner (u,v in 0..1) per loop corner — TL,TR,BR,BL on every face. */
    private static final double[][] FACE_UV = {
            {0, 0, 1, 0, 1, 1, 0, 1},
            {0, 0, 1, 0, 1, 1, 0, 1},
            {0, 0, 1, 0, 1, 1, 0, 1},
            {0, 0, 1, 0, 1, 1, 0, 1},
            {0, 0, 1, 0, 1, 1, 0, 1},
            {0, 0, 1, 0, 1, 1, 0, 1},
    };

    /** Directional shading per face index (front, back, right, left, top, bottom). */
    private static final double[] SHADE = {1.00, 0.62, 0.82, 0.66, 1.00, 0.50};

    private final int width,height;private final boolean slim;private boolean layers=true;
    private final double yaw=.35,pitch=.12,zoom=1;
    private int[] frameBuffer;private float[] zBuffer;private final int[] skinPixels;private final int skinWidth=64,skinHeight=64;
    private final double[] geometryX=new double[96],geometryY=new double[96],geometryZ=new double[96];
    private final double[][] faceBuffer=new double[72][23];private final Integer[] faceOrder=new Integer[72];
    private final java.util.Comparator<Integer> depthOrder=(a,b)->Double.compare(faceBuffer[b][16],faceBuffer[a][16]);
    private final boolean[] overlayVisible=new boolean[6];
    SkinRasterizer(int[] pixels,boolean slim,int width,int height){this.skinPixels=pixels;this.slim=slim;this.width=width;this.height=height;
        int[][] areas={{32,0,32,16},{16,32,24,16},{40,32,16,16},{48,48,16,16},{0,32,16,16},{0,48,16,16}};
        for(int i=0;i<6;i++){int[] a=areas[i];for(int y=a[1];y<a[1]+a[3];y++)for(int x=a[0];x<a[0]+a[2];x++)if((pixels[y*64+x]>>>24)>=8)overlayVisible[i]=true;}
    }
    private int getWidth(){return width;}private int getHeight(){return height;}
    private void ensureBuffers(int w,int h){frameBuffer=new int[w*h];zBuffer=new float[w*h];}
    int[] render() {
        int w = (int) Math.max(1, getWidth());
        int h = (int) Math.max(1, getHeight());
        ensureBuffers(w, h);

        boolean legacy = this.skinHeight < 64; // 64x32 skins have no overlay layer
        int boxCount = legacy||!layers ? PARTS.length : PARTS.length * 2;

        double t = 0;
        double sway = Math.sin(t * 0.5) * 0.12;           // gentle idle turntable
        double swing = Math.sin(t * 1.8) * 0.45;          // limb swing amplitude
        double renderYaw = this.yaw + sway;
        double cyaw = Math.cos(renderYaw);
        double syaw = Math.sin(renderYaw);
        double cp = Math.cos(this.pitch);
        double sp = Math.sin(this.pitch);

        // --- transform every box's 8 corners into view space ----------------
        double[] viewX = geometryX;
        double[] viewY = geometryY;
        double[] viewZ = geometryZ;

        for (int b = 0; b < boxCount; b++) {
            Part part = PARTS[b % PARTS.length];
            boolean overlay = b >= PARTS.length;
            if(overlay&&!overlayVisible[b%PARTS.length])continue;
            double angle = swing * part.swingSign();
            double sa = Math.sin(angle);
            double ca = Math.cos(angle);
            double sb = Math.sin(part.splay());
            double cb = Math.cos(part.splay());
            double grow = overlay ? (b%PARTS.length==0?.5:.25) : 0;
            double hw = (slim&&(b%PARTS.length==2||b%PARTS.length==3)?3:part.w()) / 2.0 + grow;
            double hh = part.h() / 2.0 + grow;
            double hd = part.d() / 2.0 + grow;

            for (int c = 0; c < 8; c++) {
                double lx = (c & 1) == 0 ? -hw : hw;
                double ly = (c & 2) == 0 ? -hh : hh;
                double lz = (c & 4) == 0 ? -hd : hd;
                // pivot-relative offset, rotated: swing about X, splay about Z
                double ox = part.cx() + lx;
                double oy = part.cy() + ly;
                double oz = part.cz() + lz;
                double oy1 = oy * ca - oz * sa;
                double oz1 = oy * sa + oz * ca;
                double ox2 = ox * cb - oy1 * sb;
                double oy2 = ox * sb + oy1 * cb;
                double pivotX=slim&&b%PARTS.length==2?-5.5:slim&&b%PARTS.length==3?5.5:part.px();
                double wx = pivotX + ox2;
                double wy = part.py() + oy2;
                double wz = part.pz() + oz1;
                // world → view: yaw about Y, then pitch about X (orbit y=16)
                double wy1 = wy - 16;
                double vz1 = -wx * syaw + wz * cyaw;
                int index = b * 8 + c;
                viewX[index] = wx * cyaw + wz * syaw;
                viewY[index] = wy1 * cp - vz1 * sp;
                viewZ[index] = wy1 * sp + vz1 * cp;
            }
        }

        // --- project + depth-sort the faces ---------------------------------
        // face record: 4 screen pts (8) + 4 uv pairs (8) + avgDist + box + face
        double[][] faces = faceBuffer;
        int count = 0;

        double originX = w / 2.0;
        double originY = h * 0.55;
        double scale = BASE_SCALE * this.zoom * Math.min(w / 320.0, h / 340.0);

        // Texture-rect scale: UVs are authored on a 64x64 (or 64x32) grid;
        // HD skins (128x128 etc.) scale linearly.
        double su = this.skinWidth / 64.0;
        double sv = this.skinHeight / (legacy ? 32.0 : 64.0);

        for (int b = 0; b < boxCount; b++) {
            Part part = PARTS[b % PARTS.length];
            boolean overlay = b >= PARTS.length;
            if(overlay&&!overlayVisible[b%PARTS.length])continue;
            int u = (overlay ? part.ou() : part.u());
            int v = (overlay ? part.ov() : part.v());
            double bw = slim&&(b%PARTS.length==2||b%PARTS.length==3)?3:part.w();
            double bh = part.h();
            double bd = part.d();
            // left limbs on legacy 64x32 skins reuse the right-limb UV area
            // (indices 3 = left arm, 5 = left leg); the 64x64 layout's left-
            // limb regions don't exist on the old sheet.
            if (legacy && !overlay && (b == 3 || b == 5)) {
                u = PARTS[b - 1].u();
                v = PARTS[b - 1].v();
            }
            // Box-unwrap rects in FACE_LOOP order (64-grid units). Side
            // rects pair with the verified loops: +x = vanilla "left" rect,
            // −x = vanilla "right" rect, so side faces wrap continuously.
            for (int f = 0; f < 6; f++) {
                int[] loop = FACE_LOOP[f];
                double rx=switch(f){case 0,4->u+bd;case 1->u+bd+bw+bd;case 2,5->u+bd+bw;default->u;};
                double ry=f<4?v+bd:v,rw=f==2||f==3?bd:bw,rh=f<4?bh:bd;
                double[] quad = faces[count];
                double distSum = 0;
                boolean behind = false;
                for (int k = 0; k < 4; k++) {
                    int vi = b * 8 + loop[k];
                    double dist = CAMERA_DIST - viewZ[vi];
                    if (dist < 1) {
                        behind = true;
                        break;
                    }
                    double proj = scale * CAMERA_DIST / dist;
                    quad[k * 2] = originX + viewX[vi] * proj;
                    quad[k * 2 + 1] = originY - viewY[vi] * proj;
                    distSum += dist;quad[19+k]=dist;
                }
                if (behind) {
                    continue;
                }
                double[] uv = FACE_UV[f];
                for (int k = 0; k < 4; k++) {
                    quad[8 + k * 2] = (rx + uv[k * 2] * rw) * su;
                    quad[9 + k * 2] = (ry + uv[k * 2 + 1] * rh) * sv;
                }
                quad[16] = distSum / 4.0;
                quad[17] = b;
                quad[18] = f;
                faces[count++] = quad;
            }
        }

        Integer[] order = faceOrder;
        for (int i = 0; i < count; i++) {
            order[i] = i;
        }
        final double[][] finalFaces = faces;
        Arrays.sort(order,0,count,depthOrder);

        // --- rasterize with per-pixel depth test -----------------------------
        Arrays.fill(this.frameBuffer, 0, w * h, 0x00000000);
        Arrays.fill(this.zBuffer, 0, w * h, Float.MAX_VALUE);
        for (int i = 0; i < count; i++) {
            double[] quad = finalFaces[order[i]];
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            rasterizeQuad(quad, (int) quad[17]);
            if(i%8==7)java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
        }

        return frameBuffer;
    }
    private void rasterizeQuad(double[] quad, int boxIndex) {
        boolean overlay = boxIndex >= PARTS.length;
        rasterizeTri(quad, 0, 1, 2, overlay);
        rasterizeTri(quad, 0, 2, 3, overlay);
    }

    private void rasterizeTri(double[] quad, int a, int b, int c, boolean overlay) {
        double x1 = quad[a * 2];
        double y1 = quad[a * 2 + 1];
        double x2 = quad[b * 2];
        double y2 = quad[b * 2 + 1];
        double x3 = quad[c * 2];
        double y3 = quad[c * 2 + 1];
        double u1 = quad[8 + a * 2];
        double v1 = quad[9 + a * 2];
        double u2 = quad[8 + b * 2];
        double v2 = quad[9 + b * 2];
        double u3 = quad[8 + c * 2];
        double v3 = quad[9 + c * 2];
        double z1 = quad[19+a];
        double z2 = quad[19+b];
        double z3 = quad[19+c];

        double area = (x2 - x1) * (y3 - y1) - (y2 - y1) * (x3 - x1);
        if (Math.abs(area) < 1e-9) {
            return;
        }
        double invArea = 1.0 / area;

        int minX = Math.max(0, (int) Math.ceil(Math.min(x1, Math.min(x2, x3)) - 0.5));
        int maxX = Math.min((int) getWidth() - 1, (int) Math.floor(Math.max(x1, Math.max(x2, x3)) + 0.5));
        int minY = Math.max(0, (int) Math.ceil(Math.min(y1, Math.min(y2, y3)) - 0.5));
        int maxY = Math.min((int) getHeight() - 1, (int) Math.floor(Math.max(y1, Math.max(y2, y3)) + 0.5));
        if (minX > maxX || minY > maxY) {
            return;
        }

        double shade = SHADE[(int) quad[18]];
        int[] pixels = this.skinPixels;
        int sw = this.skinWidth;
        int sh = this.skinHeight;
        int[] buffer = this.frameBuffer;
        float[] zbuf = this.zBuffer;
        int bufW = (int) getWidth();

        for (int py = minY; py <= maxY; py++) {
            int rowStart = py * bufW;
            for (int px = minX; px <= maxX; px++) {
                double cx = px + 0.5;
                double cyy = py + 0.5;
                // signed-area barycentrics; w1 belongs to vertex c, w2 to b
                double w1 = ((x2 - x1) * (cyy - y1) - (y2 - y1) * (cx - x1)) * invArea;
                double w2 = ((cx - x1) * (y3 - y1) - (cyy - y1) * (x3 - x1)) * invArea;
                double w0 = 1.0 - w1 - w2;
                if (w0 < -1e-4 || w1 < -1e-4 || w2 < -1e-4) {
                    continue;
                }
                int idx = rowStart + px;
                double inverse=w0/z1+w2/z2+w1/z3;
                float z = (float)(1/inverse);
                if (z >= zbuf[idx]) {
                    continue; // behind something already drawn
                }
                double u = (u1*w0/z1+u2*w2/z2+u3*w1/z3)/inverse;
                double v = (v1*w0/z1+v2*w2/z2+v3*w1/z3)/inverse;
                int tx = (int) u;
                int ty = (int) v;
                if (tx < 0) {
                    tx = 0;
                }
                if (ty < 0) {
                    ty = 0;
                }
                if (tx >= sw) {
                    tx = sw - 1;
                }
                if (ty >= sh) {
                    ty = sh - 1;
                }
                int argb = pixels[ty * sw + tx];
                int alpha = argb >>> 24;
                if (overlay) {
                    if (alpha < 8) {
                        continue; // untouched overlay texel: skip entirely
                    }
                } else if (alpha < 128) {
                    continue; // transparent base texel (legacy limb bottoms)
                }
                int r = (int) (((argb >> 16) & 0xFF) * shade);
                int g = (int) (((argb >> 8) & 0xFF) * shade);
                int bl = (int) ((argb & 0xFF) * shade);
                boolean opaque = alpha > 250 || !overlay;
                if (opaque) {
                    zbuf[idx] = z;
                    buffer[idx] = 0xFF000000 | (Math.min(255, r) << 16)
                            | (Math.min(255, g) << 8) | Math.min(255, bl);
                } else {
                    // semi-transparent overlay: blend over the destination
                    zbuf[idx] = z;
                    int dst = buffer[idx];
                    double af = alpha / 255.0;
                    int dr = (dst >> 16) & 0xFF;
                    int dg = (dst >> 8) & 0xFF;
                    int db = dst & 0xFF;
                    int mr = (int) (r * af + dr * (1 - af));
                    int mg = (int) (g * af + dg * (1 - af));
                    int mb = (int) (bl * af + db * (1 - af));
                    buffer[idx] = 0xFF000000 | (Math.min(255, mr) << 16)
                            | (Math.min(255, mg) << 8) | Math.min(255, mb);
                }
            }
        }
    }
}
