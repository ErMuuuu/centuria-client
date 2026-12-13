package dev.freebuff.launcher.ui;

import javafx.animation.AnimationTimer;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;

import java.util.Arrays;

/**
 * Interactive 3D Minecraft player-model preview — a texture-mapped software
 * rasterizer with a z-buffer on a plain {@link Canvas}.
 *
 * <p>Geometry follows the vanilla box model: six parts (head, body, arms,
 * legs), each rendered as its base cube plus the 64x64 overlay cube
 * (hat/jacket/sleeves/pants) slightly inflated. Faces are projected with a
 * pinhole camera, then rasterized as UV-interpolated triangles sampling the
 * real skin texels with per-pixel depth testing and alpha blending —
 * overlays composite over the base layer exactly like the game.</p>
 *
 * <p>Interaction: drag to rotate (yaw + clamped pitch), mouse wheel to
 * zoom, gentle idle sway and limb swing. The frame goes into an offscreen
 * int buffer flushed with one bulk {@code setPixels} call.</p>
 */
public final class SkinPreview3D extends Canvas {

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

    private final javafx.beans.property.ObjectProperty<Image> skin =
            new javafx.beans.property.SimpleObjectProperty<>();

    private double yaw = 0.35;
    private double pitch = 0.12;
    private double zoom = 1.0;
    private double time;
    private boolean slim,layers=true,animating,dirty=true,active=true;
    private long paintedAt,renderedFrames;
    private javafx.stage.Window owner;
    private final javafx.beans.value.ChangeListener<Boolean> windowState=(o,a,b)->windowChanged();
    private final javafx.beans.value.ChangeListener<javafx.stage.Window> sceneWindow=(o,a,b)->attachWindow(b);
    private long lastFrame = -1;

    private Point2D dragAnchor;
    private double anchorYaw;
    private double anchorPitch;

    private AnimationTimer loop;

    // Rasterizer state (reused across frames; sized to the canvas).
    private int[] frameBuffer;
    private WritableImage frameImage;
    private float[] zBuffer;

    private final double[] geometryX=new double[96],geometryY=new double[96],geometryZ=new double[96];
    private final double[][] faceBuffer=new double[72][23];
    private final Integer[] faceOrder=new Integer[72];
    private final java.util.Comparator<Integer> depthOrder=(a,b)->Double.compare(faceBuffer[b][16],faceBuffer[a][16]);
    private final boolean[] overlayVisible=new boolean[6];
    private int[] skinPixels;
    private Image lastSkin;
    private int skinWidth;
    private int skinHeight;

    /** Legacy supplier hook (AccountView polls the account's decoded skin). */
    private final java.util.function.Supplier<Image> skinSupplier;

    public SkinPreview3D(java.util.function.Supplier<Image> skinSupplier, double width, double height) {
        this.skinSupplier = skinSupplier;
        setWidth(width);
        setHeight(height);
        getStyleClass().add("skin-preview");

        setCursor(javafx.scene.Cursor.OPEN_HAND);
        setOnMousePressed(e -> {
            requestFocus();setCursor(javafx.scene.Cursor.CLOSED_HAND);
            this.dragAnchor = new Point2D(e.getX(), e.getY());
            this.anchorYaw = this.yaw;
            this.anchorPitch = this.pitch;
        });
        setOnMouseDragged(e -> {
            if (this.dragAnchor != null) {
                this.yaw = this.anchorYaw + (e.getX() - this.dragAnchor.getX()) * DRAG_SPEED;
                this.pitch = clampPitch(this.anchorPitch
                        + (e.getY() - this.dragAnchor.getY()) * DRAG_SPEED);invalidate();
            }
        });
        setOnMouseReleased(e -> {this.dragAnchor=null;setCursor(javafx.scene.Cursor.OPEN_HAND);});
        setOnMouseExited(e -> {this.dragAnchor=null;setCursor(javafx.scene.Cursor.OPEN_HAND);});
        setOnScroll(e -> {
            if(!e.isControlDown())return;
            double factor = e.getDeltaY() > 0 ? 1.1 : 0.9;
            this.zoom = Math.max(0.65, Math.min(1.7, this.zoom * factor));invalidate();e.consume();
        });

        this.loop = new AnimationTimer() {
            @Override
            public void handle(long now) {
                tick(now);
            }
        };
        installLifecycle();
    }

    /** Replaces the rendered skin (call on the FX thread; null = default). */
    public void setSkin(Image skin) {
        Image next=skin==null?Skins.defaultPreviewSkin():skin;
        if(next!=this.skin.get()){lastSkin=null;skinPixels=null;getGraphicsContext2D().clearRect(0,0,getWidth(),getHeight());if(frameBuffer!=null){Arrays.fill(frameBuffer,0);frameImage.getPixelWriter().setPixels(0,0,(int)frameImage.getWidth(),(int)frameImage.getHeight(),PixelFormat.getIntArgbInstance(),frameBuffer,0,(int)frameImage.getWidth());}}
        this.skin.set(next);invalidate();
    }

    /** Seed decoded pixels and an already rendered first frame; call only on the FX thread. */
    void prepared(PreparedSkinAssets.Assets assets){
        if(assets==null||skin.get()!=assets.texture())return;
        this.skinPixels=assets.pixels();this.skinWidth=64;this.skinHeight=64;this.lastSkin=assets.texture();
        int[][] areas={{32,0,32,16},{16,32,24,16},{40,32,16,16},{48,48,16,16},{0,32,16,16},{0,48,16,16}};
        for(int i=0;i<6;i++){overlayVisible[i]=false;int[] a=areas[i];for(int y=a[1];y<a[1]+a[3];y++)for(int x=a[0];x<a[0]+a[2];x++)if((skinPixels[y*64+x]>>>24)>=8)overlayVisible[i]=true;}
        if(!animating&&layers&&Math.abs(yaw-.35)<.001&&Math.abs(pitch-.12)<.001&&zoom==1&&slim==assets.slim()){
            var g=getGraphicsContext2D();g.clearRect(0,0,getWidth(),getHeight());g.setImageSmoothing(false);double scale=Math.min(getWidth()/PreparedSkinAssets.WIDTH,getHeight()/PreparedSkinAssets.HEIGHT);double w=PreparedSkinAssets.WIDTH*scale,h=PreparedSkinAssets.HEIGHT*scale;g.drawImage(assets.firstFrame(),(getWidth()-w)/2,(getHeight()-h)/2,w,h);
        }
    }

    public Image getSkin() {
        return this.skin.get();
    }

    public void setSlim(boolean value){slim=value;invalidate();}
    public void setLayers(boolean value){layers=value;invalidate();}
    public void setAnimating(boolean value){animating=value;time=0;invalidate();}
    public void zoomIn(){zoom=Math.min(1.7,zoom*1.1);invalidate();}
    public void zoomOut(){zoom=Math.max(.65,zoom*.9);invalidate();}
    public void front(){yaw=0;pitch=.08;invalidate();}
    public void back(){yaw=Math.PI;pitch=.08;invalidate();}
    public void resetView(){yaw=.35;pitch=.12;zoom=1;invalidate();}
    private void invalidate(){dirty=true;if(loop!=null&&active&&getScene()!=null)loop.start();}
    private void installLifecycle(){
        widthProperty().addListener((o,a,b)->invalidate());heightProperty().addListener((o,a,b)->invalidate());
        sceneProperty().addListener((o,old,scene)->{if(old!=null)old.windowProperty().removeListener(sceneWindow);if(scene!=null){scene.windowProperty().addListener(sceneWindow);attachWindow(scene.getWindow());}else{attachWindow(null);pause();}});
        visibleProperty().addListener((o,a,b)->{if(b)resume();else pause();});
        setFocusTraversable(true);setAccessibleText("Minecraft skin preview");
        setOnKeyPressed(e->{switch(e.getCode()){case LEFT->yaw-=.15;case RIGHT->yaw+=.15;case UP->pitch=clampPitch(pitch-.1);case DOWN->pitch=clampPitch(pitch+.1);case ADD,PLUS,EQUALS->zoom=Math.min(1.7,zoom*1.1);case SUBTRACT,MINUS->zoom=Math.max(.65,zoom*.9);case HOME->resetView();default->{return;}}invalidate();e.consume();});
    }
    private void attachWindow(javafx.stage.Window window){
        if(owner!=null){owner.showingProperty().removeListener(windowState);if(owner instanceof javafx.stage.Stage stage)stage.iconifiedProperty().removeListener(windowState);}
        owner=window;if(owner!=null){owner.showingProperty().addListener(windowState);if(owner instanceof javafx.stage.Stage stage)stage.iconifiedProperty().addListener(windowState);}windowChanged();
    }
    private void windowChanged(){if(owner!=null&&owner.isShowing()&&(!(owner instanceof javafx.stage.Stage stage)||!stage.isIconified()))resume();else pause();}

    /** Stops the render loop for good (owning view discarded). */
    public void dispose() {
        attachWindow(null);
        if (this.loop != null) {
            this.loop.stop();
            this.loop = null;
        }
    }

    /** Pauses the render loop (the owning view is hidden). */
    public void pause() {active=false;
        if (this.loop != null) {
            this.loop.stop();
        }
    }

    /** Resumes the render loop after {@link #pause()}. */
    public void resume() {active=true;dirty=true;
        if (this.loop != null) {
            this.lastFrame = -1; // avoid a huge first-frame delta
            this.loop.start();
        }
    }

    private static double clampPitch(double pitch) {
        double limit = Math.toRadians(80);
        return Math.max(-limit, Math.min(limit, pitch));
    }

    private void tick(long now) {
        if(!active||getScene()==null||owner==null||!owner.isShowing()||(owner instanceof javafx.stage.Stage stage&&stage.isIconified())){loop.stop();return;}
        if(now-paintedAt<33_333_333L)return;
        boolean motion=animating&&UiMotion.allowed(this);
        if(lastFrame>=0&&motion)time+=Math.min(.05,(now-lastFrame)/1e9);lastFrame=now;
        if(skinSupplier!=null){Image supplied=skinSupplier.get();if(supplied!=skin.get()){skin.set(supplied);dirty=true;}}
        if(dirty||motion){render();renderedFrames++;paintedAt=now;dirty=false;}
        if(!motion)loop.stop();
    }

    // ------------------------------------------------------------------
    // Frame: transform → project → sort → rasterize → flush
    // ------------------------------------------------------------------

    private void render() {
        int w = (int) Math.max(1, getWidth());
        int h = (int) Math.max(1, getHeight());
        ensureBuffers(w, h);

        Image skinImage = this.skin.get();
        if (skinImage == null || skinImage.getWidth() < 8
                || skinImage.getPixelReader() == null) {
            return; // nothing cached yet (AccountView schedules the decode)
        }
        ensureSkinPixels(skinImage);

        boolean legacy = this.skinHeight < 64; // 64x32 skins have no overlay layer
        int boxCount = legacy||!layers ? PARTS.length : PARTS.length * 2;

        double t = animating&&UiMotion.allowed(this)?this.time:0;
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
            rasterizeQuad(quad, (int) quad[17]);
        }

        this.frameImage.getPixelWriter().setPixels(0, 0, w, h,
                PixelFormat.getIntArgbInstance(), this.frameBuffer, 0, w);
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        g.setImageSmoothing(false);g.drawImage(this.frameImage, 0, 0);
    }

    private void ensureBuffers(int w, int h) {
        if (this.frameBuffer == null || this.frameBuffer.length != w * h||this.frameImage.getWidth()!=w||this.frameImage.getHeight()!=h) {
            this.frameBuffer = new int[w * h];
            this.zBuffer = new float[w * h];
            this.frameImage = new WritableImage(w, h);
        }
    }

    /** Caches the skin's ARGB pixels (re-read only when the image changes). */
    private void ensureSkinPixels(Image skinImage) {
        if (skinImage == this.lastSkin && this.skinPixels != null) {
            return;
        }
        PixelReader reader = skinImage.getPixelReader();
        int sw = (int) skinImage.getWidth();
        int sh = (int) skinImage.getHeight();
        this.skinPixels = new int[sw * sh];
        reader.getPixels(0, 0, sw, sh, PixelFormat.getIntArgbInstance(),
                this.skinPixels, 0, sw);
        this.skinWidth = sw;
        this.skinHeight = sh;
        this.lastSkin = skinImage;
        int[][] areas={{32,0,32,16},{16,32,24,16},{40,32,16,16},{48,48,16,16},{0,32,16,16},{0,48,16,16}};
        for(int i=0;i<6;i++){overlayVisible[i]=false;int[] area=areas[i];for(int y=area[1];y<Math.min(sh,area[1]+area[3]);y++)for(int x=area[0];x<Math.min(sw,area[0]+area[2]);x++)if((skinPixels[y*sw+x]>>>24)>=8)overlayVisible[i]=true;}
    }

    /** Rasterizes one projected face quad as two z-tested triangles. */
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
