/** Aplikasi ini dibuat oleh Nanas untuk dikembangkan bersama dan bersifat opensource bersyarat reseller */
package com.nanzbeatles.build;

import com.android.build.api.instrumentation.InstrumentationParameters;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;

public interface StringVaultParams extends InstrumentationParameters {
    @Input
    Property<Integer> getKey0();

    @Input
    Property<Integer> getKey1();

    @Input
    Property<Integer> getBaseChar();
}
