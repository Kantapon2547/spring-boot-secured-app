package ku.restaurant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:restaurant",
		"spring.datasource.username=test",
		"spring.datasource.password=test"
})
@ActiveProfiles("test")
class RestaurantApplicationTests {

	@Test
	void contextLoads() {
	}

}
