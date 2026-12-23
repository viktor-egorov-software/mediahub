package ru.mediahub.video;

public record VideoResponse(long id, String title, String url, int durationSeconds) {
    static VideoResponse from(Video video) {
        return new VideoResponse(video.getId(), video.getTitle(), video.getUrl(), video.getDurationSeconds());
    }
}
