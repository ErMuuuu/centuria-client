package dev.freebuff.core.event;

/**
 * Published once during client shutdown (before the process exits). The
 * ConfigManager auto-save and any adapters that need to release resources
 * listen here. There is no second chance after this dispatch.
 */
public final class EventShutdown extends Event {
}
