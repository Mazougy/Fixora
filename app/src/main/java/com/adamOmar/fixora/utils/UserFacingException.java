package com.adamOmar.fixora.utils;

import androidx.annotation.StringRes;

/** Exceptions dont le message peut être traduit par l'activité appelante. */
public final class UserFacingException {
    private UserFacingException() {}

    public interface Localized {
        @StringRes int getMessageResource();
    }

    public static IllegalArgumentException argument(@StringRes int messageResource) {
        return new LocalizedIllegalArgumentException(messageResource);
    }

    public static IllegalStateException state(@StringRes int messageResource) {
        return new LocalizedIllegalStateException(messageResource);
    }

    public static SecurityException security(@StringRes int messageResource) {
        return new LocalizedSecurityException(messageResource);
    }

    private static final class LocalizedIllegalArgumentException
            extends IllegalArgumentException implements Localized {
        private final int messageResource;

        private LocalizedIllegalArgumentException(int messageResource) {
            this.messageResource = messageResource;
        }

        @Override
        public int getMessageResource() {
            return messageResource;
        }
    }

    private static final class LocalizedIllegalStateException
            extends IllegalStateException implements Localized {
        private final int messageResource;

        private LocalizedIllegalStateException(int messageResource) {
            this.messageResource = messageResource;
        }

        @Override
        public int getMessageResource() {
            return messageResource;
        }
    }

    private static final class LocalizedSecurityException
            extends SecurityException implements Localized {
        private final int messageResource;

        private LocalizedSecurityException(int messageResource) {
            this.messageResource = messageResource;
        }

        @Override
        public int getMessageResource() {
            return messageResource;
        }
    }
}
