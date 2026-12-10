package name.jurgenei.example.lineage.intake;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/customers")
public class CustomerIntakeController {

    private final CustomerIntakeService service;

    public CustomerIntakeController(CustomerIntakeService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void submit(@RequestBody CustomerIntake intake) {
        service.register(intake);
    }
}
