package com.n3.mebe.user.service.impl;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.user.dto.request.*;
import com.n3.mebe.user.dto.response.*;
import com.n3.mebe.user.dto.response.UserForTrackingResponse;
import com.n3.mebe.user.dto.response.UserOrderDetailsResponse;
import com.n3.mebe.user.dto.response.UserOrderForTrackingResponse;
import com.n3.mebe.user.entity.*;
import com.n3.mebe.catalog.entity.*;
import com.n3.mebe.order.entity.*;
import com.n3.mebe.payment.entity.*;
import com.n3.mebe.voucher.entity.*;
import com.n3.mebe.wishlist.entity.*;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.mapper.AddressMapper;
import com.n3.mebe.user.mapper.GuestMapper;
import com.n3.mebe.user.mapper.UserMapper;
import com.n3.mebe.user.mapper.UserProductMapper;
import com.n3.mebe.user.repository.*;
import com.n3.mebe.catalog.repository.*;
import com.n3.mebe.order.repository.*;
import com.n3.mebe.payment.repository.*;
import com.n3.mebe.voucher.repository.*;
import com.n3.mebe.wishlist.repository.*;
import com.n3.mebe.shared.storage.service.ICloudinaryService;
import com.n3.mebe.user.service.IUserService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService implements IUserService {

    private final IUserRepository userRepository;

    private final IAddressRepository addressRepository;

    private final IOrderRepository orderRepository;

    private final ICloudinaryService cloudinaryService;
    private final StringRedisTemplate stringRedisTemplate;

    private final AddressMapper addressMapper;

    private final UserMapper userMapper;

    private final UserProductMapper userProductMapper;

    private final GuestMapper guestMapper;

    @Override
    public User getUserById(int id){
        return userRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.NO_USER_EXIST));
    }

    @Override
    public User getUserByEmail(String email) {
        if(userRepository.existsByEmail(email)){
            return userRepository.findByEmail(email);
        }else{
            throw new AppException(ErrorCode.EMAIL_NO_EXIST);
        }
    }

    public User getUserByUserName(String username){
        User user = userRepository.findByUsername(username);
        if(user == null){
            throw new AppException(ErrorCode.NO_USER_EXIST);
        }
        return user;
    }

    public List<UserAddressResponse> getUserAddresses(int userId) {
        return addressMapper.toUserAddressResponseList(addressRepository.findByUserUserId(userId));
    }

    private List<UserOrderForTrackingResponse> getOrdersForTrackingList(int userId) {
        // 1 query lấy đơn + chi tiết + sản phẩm (trước: 1 query cho mỗi đơn)
        List<Order> list = orderRepository.findWithDetailsByUserId(userId);
        List<UserOrderForTrackingResponse> orderResponseList = new ArrayList<>();

        for (Order order : list) {
            UserOrderForTrackingResponse response = new UserOrderForTrackingResponse();
            response.setOrderId(order.getOrderId());
            response.setStatus(order.getStatus());
            response.setCreatedAt(order.getCreatedAt());
            response.setItems(toOrderDetailsForTracking(order.getOrderDetails()));
            orderResponseList.add(response);
        }

        return orderResponseList;
    }

    private List<UserOrderDetailsResponse> toOrderDetailsForTracking(List<OrderDetail> list) {
        List<UserOrderDetailsResponse> orderResponseList = new ArrayList<>();

        for (OrderDetail orderDetail : list) {
            UserOrderDetailsResponse response = new UserOrderDetailsResponse();

            response.setOdId(orderDetail.getOdId());
            response.setProduct(userProductMapper.toUserProductResponse(orderDetail.getProduct()));
            response.setQuantity(orderDetail.getQuantity());
            response.setPrice(orderDetail.getPrice());
            response.setSalePrice(orderDetail.getSalePrice());
            orderResponseList.add(response);
        }

        return orderResponseList;
    }

    private boolean checkPasswordRedis(String password) {
        String passwordKey = "password:" + password;
        String storedOtp = stringRedisTemplate.opsForValue().get(passwordKey);

        // check xem mật khẩu trên redis còn tồn tại không và có metch với mật khẩu đã nhập
        if (storedOtp != null && storedOtp.equals(password)) {
            //nếu có thì xóa redis
            invalidatePassword(password);
            return true;
        } else {
            return false;
        }
    }

    private void invalidatePassword(String password) {
        String passwordKey = "password:" + password;
        stringRedisTemplate.delete(passwordKey);
    }

    @Override
    public boolean createUser(UserCreateRequest request){
        boolean check = false;
        User user = new User();
        UserRole role = UserRole.MEMBER;

        String avatar = "https://i.pinimg.com/564x/ed/da/65/edda65c3e3f12f2c75500c4296d3fced.jpg";
        int point = 0;
        UserStatus status = UserStatus.ACTIVE;

        if (userRepository.existsByEmail(request.getEmail())){
            throw new AppException(ErrorCode.EMAIL_EXIST);
        }else if (userRepository.existsByUsername(request.getUsername())){
            throw new AppException(ErrorCode.USERNAME_EXIST);
        }else if(userRepository.existsByPhoneNumber(request.getPhoneNumber())){
            throw new AppException(ErrorCode.PHONE_NUMBER_EXIST);
        } else {
            user.setFirstName(request.getFirstName());
            user.setLastName(request.getLastName());

            user.setEmail(request.getEmail());

            user.setUsername(request.getUsername());
            PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);
            user.setPassword(passwordEncoder.encode(request.getPassword()));

            user.setRole(role);
            user.setBirthOfDate(request.getBirthOfDate());
            user.setPhoneNumber(request.getPhoneNumber());
            user.setAvatar(avatar);
            user.setPoint(point);
            user.setStatus(status);

            Date now = new Date();// lấy thời gian hiện tại

            user.setCreateAt(now);
            user.setUpdateAt(now);
            user.setDeleteAt(null);

            userRepository.save(user);
            check = true;
        }

        return check;
    }

    @Override
    public boolean createUserGoogle(GoogleUser request) {
        boolean check = false;
        if(request != null){

            User user = userRepository.findByEmail(request.getEmail());
            if(user != null){
                return true;
            }else {

                user = new User();
                UserRole role = UserRole.MEMBER;

                int point = 0;
                UserStatus status = UserStatus.ACTIVE;

                user.setFirstName(request.getName());
                user.setLastName(request.getFamilyName());

                user.setUsername(request.getEmail());
                user.setEmail(request.getEmail());

                user.setRole(role);

                user.setAvatar(request.getPicture());
                user.setPoint(point);
                user.setStatus(status);

                Date now = new Date();// lấy thời gian hiện tại

                user.setCreateAt(now);
                user.setUpdateAt(now);
                user.setDeleteAt(null);

                userRepository.save(user);
                check = true;
            }
        }
        return check;
    }

    @Override
    public boolean createUserForAdmin(UserCreateForAdminRequest request) {
        boolean check = false;
        User user = new User();
        UserRole role = UserRole.MEMBER;

        String avatar = "https://i.pinimg.com/564x/ed/da/65/edda65c3e3f12f2c75500c4296d3fced.jpg";
        int point = 0;
        UserStatus status = UserStatus.ACTIVE;

        if (userRepository.existsByEmail(request.getEmail())){
            throw new AppException(ErrorCode.EMAIL_EXIST);
        }else if (userRepository.existsByUsername(request.getUsername())){
            throw new AppException(ErrorCode.USERNAME_EXIST);
        }else if(userRepository.existsByPhoneNumber(request.getPhoneNumber())){
            throw new AppException(ErrorCode.PHONE_NUMBER_EXIST);
        } else {
            user.setFirstName(request.getFirstName());
            user.setLastName(request.getLastName());

            user.setEmail(request.getEmail());

            user.setUsername(request.getUsername());
            PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);
            user.setPassword(passwordEncoder.encode(request.getPassword()));

            if (request.getRole() != null) {
                user.setRole(request.getRole());
            }else {
                user.setRole(role);
            }

            user.setBirthOfDate(request.getBirthOfDate());
            user.setPhoneNumber(request.getPhoneNumber());
            user.setAvatar(avatar);

            if(request.getPoint() != 0){
                user.setPoint(request.getPoint());
            }else {
                user.setPoint(point);
            }

            if (request.getStatus() != null) {
                user.setStatus(request.getStatus());
            }else {
                user.setStatus(status);
            }

            Date now = new Date();// lấy thời gian hiện tại

            user.setCreateAt(now);
            user.setUpdateAt(now);
            user.setDeleteAt(null);

            userRepository.save(user);
            check = true;
        }

        return check;
    }

    @Override
    public boolean updateUserById(int id, UserUpdateRequest request){
        boolean check = false;

        User user = getUserById(id);

        user.setAvatar(request.getAvatar());
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());

        user.setBirthOfDate(request.getBirthOfDate());
        user.setPhoneNumber(request.getPhoneNumber());

        Date now = new Date();
        user.setUpdateAt(now);

        userRepository.save(user);
        check = true;

        return check ;
    }

    @Override
    public boolean setAvatar(int id, MultipartFile file) {
        boolean check = false;
        String folder = "Avatar User";

        String urlAvatar = cloudinaryService.saveFileToFolder(file , folder);
        if(urlAvatar != null){
            User user = getUserById(id);

            user.setAvatar(urlAvatar);
            userRepository.save(user);
            check = true;
        }

        return check;
    }

    @Override
    public boolean updateGuestToUser(UserCreateRequest request){
        boolean check = false;
        User user = new User();
        UserRole role = UserRole.MEMBER;

        String avatar = "https://i.pinimg.com/564x/ed/da/65/edda65c3e3f12f2c75500c4296d3fced.jpg";
        int point = 0;
        UserStatus status = UserStatus.ACTIVE;
        //check xem Username da ton tai chua
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AppException(ErrorCode.USERNAME_EXIST);
        }else
            if (!userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
                    user.setFirstName(request.getFirstName());
                    user.setLastName(request.getLastName());
                    //da check thanh cong khong co Username bi trung
                    user.setUsername(request.getUsername());
                    PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);
                    user.setPassword(passwordEncoder.encode(request.getPassword()));

                    user.setRole(role);
                    user.setBirthOfDate(request.getBirthOfDate());
                    user.setPhoneNumber(request.getPhoneNumber());
                    user.setPoint(point);
                    user.setAvatar(avatar);
                    user.setStatus(status);

                    Date now = new Date();// lấy thời gian hiện tại

                    user.setCreateAt(now);
                    user.setUpdateAt(now);
                    user.setDeleteAt(null);
                    userRepository.save(user);
                    check = true;
            }else {
                throw new AppException(ErrorCode.PHONE_NUMBER_EXIST);
            }

        return check;
    }

    @Override
    public boolean updateUserByIdForAdmin(int id, UserUpdateForAdminRequest request){
        boolean check = false;

        User user = getUserById(id);
        if(user != null){
            user.setFirstName(request.getFirstName());
            user.setLastName(request.getLastName());
            user.setEmail(request.getEmail());

            user.setBirthOfDate(request.getBirthOfDate());
            user.setPhoneNumber(request.getPhoneNumber());

            if(!request.getPassword().equals(user.getPassword())){
                PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);
                user.setPassword(passwordEncoder.encode(request.getPassword()));
            }

            user.setRole(request.getRole());
            user.setPoint(request.getPoint());

            Date now = new Date();
            user.setUpdateAt(now);
            userRepository.save(user);
            check = true;
        }

        return  check;
    }

    @Override
    public boolean updateRoleForAdmin(int id, UserRole role){
        boolean check = false;

        User user = getUserById(id);

        if (user != null && user.getRole() == UserRole.ADMIN) {
            user.setRole(role);

            Date now = new Date();
            user.setUpdateAt(now);
            userRepository.save(user);
            check = true;
        }

        return  check;
    }

    @Override
    public boolean setStatusUserForAdmin(int id, UserStatus status) {
        boolean check = false;
        User user = getUserById(id);
        if (user != null && user.getRole() != UserRole.ADMIN) {
            user.setStatus(status);
            Date now = new Date();
            user.setUpdateAt(now);
            userRepository.save(user);
            check = true;
        }
        return  check;
    }

    @Override
    public void deleteUserById(int id){
        userRepository.deleteById(id);
    }

    @Override
    public String changePassword(int id, String oldPassword, String newPassword) {
        User user = getUserById(id);

        String msg;
        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);
        boolean check = passwordEncoder.matches(oldPassword, user.getPassword());
        // Nếu trạng thái là quên thì mới vào
        if (user.getStatus() == UserStatus.FORGOT_PASSWORD) {
            boolean checkRedis = checkPasswordRedis(oldPassword);
            //check xem redis mật khẩu còn hạn không
            if(!checkRedis){
                throw new AppException(ErrorCode.PASSWORD_TIME_OUT);
            }else {

                //nếu còn hạn thì save mật khẩu mới và set lại status là active
                user.setPassword(passwordEncoder.encode(newPassword));
                user.setStatus(UserStatus.ACTIVE);
                userRepository.save(user);
                return "Thay đổi mật khẩu thành công";
            }
        }

        // Nếu không là forgot thì xuống đây update mật khẩu
        if (check) {
            user.setPassword(passwordEncoder.encode(newPassword));
            userRepository.save(user);
            msg = "Thay đổi mật khẩu thành công";
        }else{
            msg = "Mật khẩu cũ không khớp";
        }
        return msg;
    }

    @Override
    public List<UserResponse> getAllUser(){
        return userRepository.findAll().stream().map(userMapper::toUserResponse).toList();
    }

    @Override
    public UserResponse getUserByIdResponse(int id){
        return userMapper.toUserResponse(getUserById(id));
    }

    @Override
    public UserForTrackingResponse getUserTrackingByIdResponse(int id) {

        UserForTrackingResponse userResponse = new UserForTrackingResponse();
        userResponse.setUserId(id);
        userResponse.setOrder(getOrdersForTrackingList(id));
        return userResponse;
    }

    @Override
    public UserResponse getUserByUserNameResponse(String username){
        return userMapper.toUserResponse(getUserByUserName(username));
    }

    @Override
    public UserResponse getUserByEmailResponse(String email) {
        return userMapper.toUserResponse(getUserByEmail(email));
    }

    @Override
    public GuestResponse getGuestByEmailResponse(String email) {
        //lấy ra user by email
        Order order = orderRepository.findFirstByEmailOrderByCreatedAtAsc(email);

        if(order == null){
            throw new AppException(ErrorCode.EMAIL_NO_EXIST);
        }
        return guestMapper.toGuestResponse(order);
    }

    @Override
    public List<UserResponse> searchUserByNameForAdmin(String name) {
        return userRepository.findByName(name).stream().map(userMapper::toUserResponse).toList();
    }
}