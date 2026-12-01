package vn.rikkei.cinemabox.booking;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.InvalidStateException;
import vn.rikkei.cinemabox.common.NotEnoughSeatsException;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.payment.PaymentGateway;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@Service
public class BookingService {

    private static final String CONFIRMED = "CONFIRMED";

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final ShowtimeRepository showtimeRepository;
    private final PaymentGateway paymentGateway;

    public BookingService(BookingRepository bookingRepository, CustomerRepository customerRepository,
                          ShowtimeRepository showtimeRepository, PaymentGateway paymentGateway) {
        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.showtimeRepository = showtimeRepository;
        this.paymentGateway = paymentGateway;
    }

    /**
     * Đặt vé trong MỘT transaction:
     * 1. kiểm tra khách và suất chiếu tồn tại (404);
     * 2. trừ ghế bằng một câu UPDATE có điều kiện "available_seats >= quantity" (không đủ -> 409);
     *    câu UPDATE giữ khoá dòng suất chiếu đến hết transaction nên các request cùng suất chiếu xếp hàng,
     *    request sau luôn thấy số ghế đã cập nhật;
     * 3. gọi cổng thanh toán; nếu bị từ chối, PaymentFailedException (RuntimeException) làm transaction
     *    rollback, bước trừ ghế bị huỷ theo, chưa có vé nào được lưu;
     * 4. lưu vé CONFIRMED kèm payment_ref.
     */
    @Transactional
    public BookingResponse create(BookingRequest req) {
        Customer customer = customerRepository.findById(req.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + req.customerId()));
        Showtime showtime = showtimeRepository.findById(req.showtimeId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + req.showtimeId()));

        int quantity = req.quantity();

        if (showtimeRepository.reserveSeats(showtime.getId(), quantity) == 0) {
            throw new NotEnoughSeatsException("Suất chiếu id=" + showtime.getId() + " không còn đủ " + quantity + " ghế");
        }

        long total = showtime.getPrice() * quantity;
        if ("GOLD".equals(customer.getMemberLevel())) {
            total = total * 95 / 100;
        }

        String paymentRef = paymentGateway.charge(customer.getId(), total);

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setShowtime(showtime);
        booking.setQuantity(quantity);
        booking.setTotalAmount(total);
        booking.setStatus(CONFIRMED);
        booking.setPaymentRef(paymentRef);
        booking.setCreatedAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        return BookingResponse.from(bookingRepository.saveAndFlush(booking));
    }

    /** Huỷ vé CONFIRMED: đổi trạng thái và trả ghế trong cùng một transaction. */
    @Transactional
    public BookingResponse cancel(Long id) {
        Booking existing = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));
        Long showtimeId = existing.getShowtime().getId();
        int quantity = existing.getQuantity();

        if (bookingRepository.markCancelled(id) == 0) {
            throw new InvalidStateException("Vé id=" + id + " không ở trạng thái CONFIRMED");
        }
        showtimeRepository.releaseSeats(showtimeId, quantity);

        return BookingResponse.from(bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id)));
    }
}
