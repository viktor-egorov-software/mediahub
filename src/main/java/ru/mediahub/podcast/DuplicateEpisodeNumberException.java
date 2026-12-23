package ru.mediahub.podcast;

public class DuplicateEpisodeNumberException extends RuntimeException {
    private final String field;

    DuplicateEpisodeNumberException(int number, String field) {
        super("Номер эпизода " + number + " повторяется");
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
