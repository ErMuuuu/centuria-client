package dev.freebuff.core.event;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as an event subscriber. The method must:
 * <ul>
 *   <li>be public,</li>
 *   <li>return {@code void},</li>
 *   <li>take exactly one parameter assignable from the dispatched event type.</li>
 * </ul>
 *
 * <p>Example:
 * <pre>{@code
 * @Subscribe(priority = Priority.HIGH)
 * public void onRender(EventRender2D event) { ... }
 * }</pre>
 * Subscribers are bound to cached {@code MethodHandle}s at registration
 * time; dispatch performs no reflection and allocates nothing.</p>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Subscribe {

    /** Dispatch order control; higher priority runs first. */
    Priority priority() default Priority.NORMAL;
}
