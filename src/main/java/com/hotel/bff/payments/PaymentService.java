package com.hotel.bff.payments;

import com.hotel.bff.events.HotelEventPublisher;
import com.hotel.bff.payments.dto.PaymentAcceptedDto;
import com.hotel.bff.payments.dto.PaymentRequestDto;
import com.hotel.bff.reservations.ReservationStatus;
import com.hotel.bff.reservations.dto.ReservationResponseDto;
import com.hotel.bff.rooms.RoomService;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {

    private final RoomService roomService;
    private final HotelEventPublisher eventPublisher;

    public PaymentService(RoomService roomService, HotelEventPublisher eventPublisher) {
        this.roomService = roomService;
        this.eventPublisher = eventPublisher;
    }

    public PaymentAcceptedDto requestPayment(Jwt jwt, PaymentRequestDto request) {
        boolean isStaff = hasRole(jwt, "ADMIN") || hasRole(jwt, "RECEPCIONISTA");
        String guestId = isStaff ? null : jwt.getSubject();
        List<ReservationResponseDto> matches = roomService.getReservations(
                null, null, guestId, request.reservationId().trim(), 1);
        if (matches.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reserva no encontrada");
        }

        ReservationResponseDto reservation = matches.get(0);
        if (ReservationStatus.CANCELADA.name().equalsIgnoreCase(reservation.status())
                || ReservationStatus.CHECKED_OUT.name().equalsIgnoreCase(reservation.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede iniciar el pago para una reserva cancelada o finalizada");
        }
        BigDecimal amount = reservation.totalAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La reserva no tiene un total válido para pagar");
        }

        String paymentId = UUID.nameUUIDFromBytes(
                ("hotel-payment:" + reservation.id()).getBytes(StandardCharsets.UTF_8)).toString();
        String currency = request.currency() == null || request.currency().isBlank()
                ? "USD"
                : request.currency().toUpperCase(Locale.ROOT);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("paymentId", paymentId);
        body.put("reservationId", reservation.id());
        body.put("amount", amount);
        body.put("currency", currency);
        body.put("mode", "SIMULATED");

        eventPublisher.publish("payment.requested", paymentId, body);
        return new PaymentAcceptedDto(paymentId, reservation.id(), amount, currency, "PENDING",
                "Pago de demostración aceptado; se procesará en dos etapas asíncronas.");
    }

    private boolean hasRole(Jwt jwt, String role) {
        List<String> groups = jwt.getClaimAsStringList("cognito:groups");
        return groups != null && groups.stream().anyMatch(group -> group.equalsIgnoreCase(role));
    }
}
