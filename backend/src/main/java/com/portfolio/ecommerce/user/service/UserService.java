package com.portfolio.ecommerce.user.service;

import com.portfolio.ecommerce.common.exception.ConflictException;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import com.portfolio.ecommerce.user.dto.AddressRequest;
import com.portfolio.ecommerce.user.dto.AddressResponse;
import com.portfolio.ecommerce.user.dto.UserRequest;
import com.portfolio.ecommerce.user.dto.UserResponse;
import com.portfolio.ecommerce.user.entity.Address;
import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.mapper.AddressMapper;
import com.portfolio.ecommerce.user.mapper.UserMapper;
import com.portfolio.ecommerce.user.repository.AddressRepository;
import com.portfolio.ecommerce.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Regras de negócio de usuários e endereços. */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final UserMapper userMapper;
    private final AddressMapper addressMapper;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
                       AddressRepository addressRepository,
                       UserMapper userMapper,
                       AddressMapper addressMapper,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.addressRepository = addressRepository;
        this.userMapper = userMapper;
        this.addressMapper = addressMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserResponse findById(UUID id) {
        return userRepository.findById(id)
                .map(userMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    @Transactional
    public UserResponse updateProfile(UUID id, UserRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));

        if (!user.getEmail().equals(request.email()) && userRepository.existsByEmail(request.email())) {
            throw new ConflictException("E-mail já está em uso por outro usuário");
        }

        user.setName(request.name());
        user.setEmail(request.email());
        user.setUpdatedAt(Instant.now());
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public void changePassword(UUID id, String currentPassword, String newPassword) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ConflictException("Senha atual incorreta");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> listAddresses(UUID userId) {
        return addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId).stream()
                .map(addressMapper::toResponse)
                .toList();
    }

    @Transactional
    public AddressResponse addAddress(UUID userId, AddressRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));

        Address address = addressMapper.toEntity(request);
        address.setUser(user);
        address.setCreatedAt(Instant.now());
        address.setUpdatedAt(Instant.now());

        boolean firstAddress = addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId).isEmpty();
        if (firstAddress) {
            address.setDefault(true);
        } else if (request.isDefault()) {
            clearCurrentDefault(userId);
            address.setDefault(true);
        }

        return addressMapper.toResponse(addressRepository.save(address));
    }

    @Transactional
    public AddressResponse updateAddress(UUID userId, UUID addressId, AddressRequest request) {
        Address address = findOwnedAddress(userId, addressId);

        address.setLabel(request.label());
        address.setStreet(request.street());
        address.setNumber(request.number());
        address.setComplement(request.complement());
        address.setDistrict(request.district());
        address.setCity(request.city());
        address.setState(request.state());
        address.setZipCode(request.zipCode());
        address.setUpdatedAt(Instant.now());

        if (request.isDefault() && !address.isDefault()) {
            clearCurrentDefault(userId);
            address.setDefault(true);
        }

        return addressMapper.toResponse(addressRepository.save(address));
    }

    @Transactional
    public void deleteAddress(UUID userId, UUID addressId) {
        addressRepository.delete(findOwnedAddress(userId, addressId));
    }

    @Transactional
    public void setDefaultAddress(UUID userId, UUID addressId) {
        List<Address> addresses = addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId);
        boolean exists = addresses.stream().anyMatch(a -> a.getId().equals(addressId));
        if (!exists) {
            throw new ResourceNotFoundException("Endereço não encontrado");
        }
        for (Address a : addresses) {
            boolean shouldBeDefault = a.getId().equals(addressId);
            if (a.isDefault() != shouldBeDefault) {
                a.setDefault(shouldBeDefault);
                a.setUpdatedAt(Instant.now());
                addressRepository.save(a);
            }
        }
    }

    private Address findOwnedAddress(UUID userId, UUID addressId) {
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Endereço não encontrado"));
        if (!address.getUser().getId().equals(userId)) {
            // 404 em vez de 403 para não vazar a existência do endereço de outro usuário
            throw new ResourceNotFoundException("Endereço não encontrado");
        }
        return address;
    }

    private void clearCurrentDefault(UUID userId) {
        addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId).stream()
                .filter(Address::isDefault)
                .findFirst()
                .ifPresent(a -> {
                    a.setDefault(false);
                    a.setUpdatedAt(Instant.now());
                    addressRepository.save(a);
                });
    }
}
