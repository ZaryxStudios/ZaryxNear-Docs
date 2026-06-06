package dev.zaryxstudios.zaryxnear;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.retry.annotation.EnableRetry;

@SpringBootApplication
@EnableRetry
public class ZaryxNearApplication {

    public static void main(
            String[] args
    ) {
        Dotenv.configure().ignoreIfMissing().systemProperties().load();

        SpringApplication.run(ZaryxNearApplication.class, args);
    }
}
