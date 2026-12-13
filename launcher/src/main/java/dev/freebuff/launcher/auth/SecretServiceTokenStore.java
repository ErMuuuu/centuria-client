package dev.freebuff.launcher.auth;

import java.io.IOException;
import com.sun.jna.*;
import com.sun.jna.ptr.PointerByReference;
import java.util.*;
import java.util.concurrent.*;

/** Linux desktop Secret Service (KWallet/GNOME Keyring), with no disk fallback.
 * Talks directly to libsecret: no helper process, command-line secrets or disk cache.
 */
final class SecretServiceTokenStore implements SecureTokenStore {
    private static final int MAX_BYTES = 2_000_000;
    private static final int MAX_ENCODED = 2_666_672;
    record Reply(int status, byte[] output, boolean error) {}
    interface Runner { Reply run(String operation, Map<String,String> attributes, byte[] input) throws Exception; }
    private final String scope;
    private final Runner runner;

    SecretServiceTokenStore(String scope) { this(scope, NativeBackend::execute); }
    SecretServiceTokenStore(String scope, Runner runner) {
        if (!scope.matches("[a-f0-9]{24}")) throw new IllegalArgumentException("Invalid vault scope");
        this.scope = scope;
        this.runner = runner;
    }
    private Reply call(String operation, String id, byte[] input) throws AuthException {
        try {
            String account = UUID.fromString(id).toString();
            Reply reply = runner.run(operation, Map.of("application", "dev.freebuff.centuria",
                    "scope", scope, "account", account), input);
            if (reply.error || reply.output.length > MAX_ENCODED) {
                Arrays.fill(reply.output, (byte) 0);
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                throw new IOException();
            }
            return reply;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AuthException(AuthException.Code.CANCELLED);
        } catch (Exception | LinkageError failure) {
            // Do not expose helper output, nested exceptions or credential data.
            throw new AuthException(AuthException.Code.STORAGE);
        }
    }
    @Override public byte[] read(String id) throws AuthException {
        Reply reply = call("lookup", id, new byte[0]);
        try {
            if (reply.status == 1 && reply.output.length == 0) return null;
            if (reply.status != 0) throw new IllegalArgumentException();
            int length = reply.output.length;
            // Accept a trailing newline from older helper-backed vaults too.
            if (length > 0 && reply.output[length - 1] == '\n') length--;
            byte[] decoded = Base64.getDecoder().decode(Arrays.copyOf(reply.output, length));
            if (decoded.length == 0 || decoded.length > MAX_BYTES) {
                Arrays.fill(decoded, (byte) 0);
                throw new IllegalArgumentException();
            }
            return decoded;
        } catch (IllegalArgumentException malformed) {
            throw new AuthException(AuthException.Code.STORAGE);
        } finally { Arrays.fill(reply.output, (byte) 0); }
    }
    @Override public void write(String id, byte[] cleartext) throws AuthException {
        if (cleartext == null || cleartext.length == 0 || cleartext.length > MAX_BYTES)
            throw new AuthException(AuthException.Code.STORAGE);
        byte[] encoded = Base64.getEncoder().encode(cleartext);
        try {
            Reply reply = call("store", id, encoded);
            Arrays.fill(reply.output, (byte) 0);
            if (reply.status != 0) throw new AuthException(AuthException.Code.STORAGE);
        } finally { Arrays.fill(encoded, (byte) 0); }
    }
    @Override public void delete(String id) throws AuthException {
        Reply reply = call("clear", id, new byte[0]);
        Arrays.fill(reply.output, (byte) 0);
        if (reply.status != 0 && reply.status != 1) throw new AuthException(AuthException.Code.STORAGE);
        // A locked keyring may skip clearing an item; verify removal.
        byte[] remaining = read(id);
        if (remaining != null) {
            Arrays.fill(remaining, (byte) 0);
            throw new AuthException(AuthException.Code.STORAGE);
        }
    }
    /** Lazy loading keeps Linux native libraries out of Windows startup. */
    private static final class NativeBackend {
        interface Secret extends Library {
            int secret_password_storev_sync(Pointer schema, Pointer attrs, String collection,
                    String label, Pointer password, Pointer cancel, PointerByReference error);
            Pointer secret_password_lookupv_sync(Pointer schema, Pointer attrs, Pointer cancel, PointerByReference error);
            int secret_password_clearv_sync(Pointer schema, Pointer attrs, Pointer cancel, PointerByReference error);
            void secret_password_free(Pointer password);
        }
        interface Glib extends Library {
            Pointer g_hash_table_new(Pointer hash, Pointer equal);
            int g_hash_table_insert(Pointer table, Pointer key, Pointer value);
            void g_hash_table_destroy(Pointer table);
            void g_error_free(Pointer error);
        }
        interface Gio extends Library {
            Pointer g_cancellable_new();
            void g_cancellable_cancel(Pointer cancel);
        }
        interface GObject extends Library { void g_object_unref(Pointer object); }
        static final Secret SECRET = Native.load("secret-1", Secret.class);
        static final Glib GLIB = Native.load("glib-2.0", Glib.class);
        static final Gio GIO = Native.load("gio-2.0", Gio.class);
        static final GObject OBJECT = Native.load("gobject-2.0", GObject.class);
        static final NativeLibrary GLIB_LIBRARY = NativeLibrary.getInstance("glib-2.0");
        static final ScheduledExecutorService CANCELLATIONS = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "centuria-keyring-cancellation"); thread.setDaemon(true); return thread;
        });
        static Reply execute(String operation, Map<String,String> attributes, byte[] input) throws Exception {
            Pointer table = GLIB.g_hash_table_new(GLIB_LIBRARY.getFunction("g_str_hash"), GLIB_LIBRARY.getFunction("g_str_equal"));
            Pointer cancel = GIO.g_cancellable_new();
            PointerByReference error = new PointerByReference();
            List<Memory> strings = new ArrayList<>();
            Thread caller = Thread.currentThread();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
            // Synchronize cancellation with unref: native cancellation must not touch a freed pointer.
            Object lifecycle = new Object(); boolean[] active = {true};
            var monitor = CANCELLATIONS.scheduleAtFixedRate(() -> {
                synchronized (lifecycle) {
                    if (active[0] && (caller.isInterrupted() || System.nanoTime() >= deadline)) GIO.g_cancellable_cancel(cancel);
                }
            }, 100, 100, TimeUnit.MILLISECONDS);
            try {
                for (var entry : attributes.entrySet()) {
                    Memory key = cString(entry.getKey());
                    Memory value = cString(entry.getValue());
                    strings.add(key); strings.add(value);
                    GLIB.g_hash_table_insert(table, key, value);
                }
                if (operation.equals("lookup")) {
                    Pointer password = SECRET.secret_password_lookupv_sync(null, table, cancel, error);
                    try {
                        if (password == null) return new Reply(1, new byte[0], error.getValue() != null);
                        int length = 0;
                        while (length <= MAX_ENCODED && password.getByte(length) != 0) length++;
                        return new Reply(0, length > MAX_ENCODED ? new byte[0] : password.getByteArray(0, length),
                                error.getValue() != null || length > MAX_ENCODED);
                    } finally { if (password != null) SECRET.secret_password_free(password); }
                }
                int status;
                if (operation.equals("store")) {
                    try (Memory password = new Memory(input.length + 1L)) {
                        password.clear(); password.write(0, input, 0, input.length);
                        status = SECRET.secret_password_storev_sync(null, table, null,
                                "Centuria Minecraft session", password, cancel, error);
                        password.clear();
                    }
                } else status = SECRET.secret_password_clearv_sync(null, table, cancel, error);
                return new Reply(status != 0 ? 0 : 1, new byte[0], error.getValue() != null);
            } finally {
                synchronized (lifecycle) { active[0] = false; monitor.cancel(false); }
                if (error.getValue() != null) GLIB.g_error_free(error.getValue());
                GLIB.g_hash_table_destroy(table);
                for (Memory string : strings) string.close();
                OBJECT.g_object_unref(cancel);
            }
        }
        static Memory cString(String value) {
            byte[] bytes = Native.toByteArray(value, "UTF-8");
            Memory memory = new Memory(bytes.length); memory.write(0, bytes, 0, bytes.length); return memory;
        }
    }
}
