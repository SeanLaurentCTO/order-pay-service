package dev.orderpay.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Full application against a real MySQL; the context and container are shared between classes. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = {
        "app.jwt.secret=integration-test-secret-0123456789abcdef",
        "app.admin.email=admin@example.com",
        "app.admin.password=admin-password"
})
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
public @interface IntegrationTest {
}
