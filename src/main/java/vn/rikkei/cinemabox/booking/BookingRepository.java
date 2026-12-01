package vn.rikkei.cinemabox.booking;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /**
     * Chuyển CONFIRMED -> CANCELLED nguyên tử (điều kiện trạng thái nằm trong câu UPDATE),
     * nên hai yêu cầu huỷ đồng thời chỉ một yêu cầu thành công. Trả 1 nếu huỷ được, 0 nếu không.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Booking b SET b.status = 'CANCELLED' WHERE b.id = :id AND b.status = 'CONFIRMED'")
    int markCancelled(@Param("id") Long id);
}
