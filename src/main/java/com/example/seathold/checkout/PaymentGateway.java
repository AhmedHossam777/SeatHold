package com.example.seathold.checkout;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;
import java.util.UUID;

@Component
public class PaymentGateway {
	private final RestClient http;

	public PaymentGateway(@Value("${checkout.gateway-url:<http://127.0.0.1:8091>}") String url) {
		var requests = new SimpleClientHttpRequestFactory();
		requests.setConnectTimeout(2000);
		requests.setReadTimeout(3000);
		this.http = RestClient.builder().baseUrl(url).requestFactory(requests).build();
	}

	Optional<Reply> charge(CheckoutOrder order) {
		try {
			var reply = http.post().uri("/charges")
			                .header("Idempotency-Key", order.getId().toString())
			                .contentType(MediaType.APPLICATION_JSON)
			                .body(new Charge(order.getAmountCents(), "USD"))
			                .retrieve().body(Reply.class);
			if (reply == null || reply.approved() == null
							|| reply.approved() != (reply.paymentRef() != null)) {
				return Optional.empty();
			}
			return Optional.of(reply);
		} catch (RestClientException unknownOutcome) {
			return Optional.empty();
		}
	}

	public record Charge(int amountCents, String currency) {}

	public record Reply(Boolean approved, UUID paymentRef) {}
}