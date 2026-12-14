package cn.bdqn;

import java.util.Arrays;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("cn.bdqn.sys.mapper")
@SpringBootApplication
public class SupermarketSystemApplication {
    public static void main(String[] args) {
        var app = new SpringApplication(SupermarketSystemApplication.class);
        if (Arrays.asList(args).contains("--account-reset")) {
            app.setAdditionalProfiles("account-reset");
            app.setWebApplicationType(WebApplicationType.NONE);
            try (var ignored = app.run(args)) {
                // Close JDBC resources after the interactive command.
            }
        } else {
            app.run(args);
        }
    }
}
