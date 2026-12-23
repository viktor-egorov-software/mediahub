package ru.mediahub.podcast;

public class DuplicateEpisodeNumberException extends RuntimeException {
    DuplicateEpisodeNumberException(int number) {
        super("Номер эпизода " + number + " повторяется");
    }
}
