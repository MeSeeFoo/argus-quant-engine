/**
 * How the evaluator runs each deployed model: one {@link
 * com.argus.modelengine.application.runner.ModelRunner} per deployment, of the kind its model is.
 * It depends only on the domain, so the evaluator, in the parent package, uses it without the
 * reader's classes, which share package-private methods with the evaluator, having to become
 * public.
 */
package com.argus.modelengine.application.runner;
