package ru.mediahub;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@OpenAPIDefinition(info = @Info(title = "MediaHub", version = "1",
        description = "Обязательные строки должны содержать хотя бы один непробельный символ. "
                + "Страницы нумеруются с нуля, по умолчанию выдаются 20 записей, максимум 100. "
                + "Для сортировки укажите поле и направление, например sort=title,asc. "
                + "Каждое успешное чтение материала по id учитывается в рейтинге."))
@SpringBootApplication
public class MediaHubApplication {
    public static void main(String[] args) {
        SpringApplication.run(MediaHubApplication.class, args);
    }
}
