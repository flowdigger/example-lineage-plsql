package name.jurgenei.example.lineage.intake;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

/** Customer payload accepted by the intake API. */
public record CustomerIntake(
        @JsonProperty("id") String customerId,
        String customerName,
        String city,
        BigDecimal annualRevenue) {
}
