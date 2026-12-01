package vn.rikkei.cinemabox.customer;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.BadRequestException;
import vn.rikkei.cinemabox.common.DuplicateResourceException;
import vn.rikkei.cinemabox.common.PageResponse;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private static final int MAX_SIZE = 25;

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse create(CreateCustomerRequest req) {
        String email = req.email().trim();
        if (customerRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email đã tồn tại: " + email);
        }

        Customer c = new Customer();
        c.setFullName(req.fullName().trim());
        c.setEmail(email);
        c.setPhone(req.phone());
        c.setMemberLevel(req.memberLevel() == null ? "STANDARD" : req.memberLevel());
        c.setCreatedAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));

        try {
            return CustomerResponse.from(customerRepository.saveAndFlush(c));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("Email đã tồn tại: " + email);
        }
    }

    public CustomerResponse getById(Long id) {
        Customer c = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + id));
        return CustomerResponse.from(c);
    }

    public PageResponse<CustomerResponse> list(int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page phải >= 0");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new BadRequestException("size phải từ 1 đến " + MAX_SIZE);
        }
        return PageResponse.from(
                customerRepository.findAll(PageRequest.of(page, size, Sort.by("id").ascending()))
                        .map(CustomerResponse::from));
    }
}
