package com.agriva.identity.service;

import com.agriva.farming.model.dto.response.FarmDetailsResponse;
import com.agriva.farming.model.dto.response.FarmListResponse;
import com.agriva.identity.models.dto.request.*;
import com.agriva.identity.models.dto.response.*;
import com.agriva.shared.security.AuthenticatedUser;

import java.util.List;
import java.util.UUID;

public interface AuthService {

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(String refreshToken);

    AuthenticatedUserInfo whoAmI();

    AuthResponse registerMaster(MasterRegisterRequest request);

    SubUserRegisteredResponse registerSubUser(SubUserRegisterRequest request, UUID farmId, String role);

    UserResponse getUserById(UUID userId, AuthenticatedUser requester);

    List<UserListResponse> getUsersByFarmId(UUID farmId);

    List<UserListResponse> getAllUsers();

    FarmDetailsResponse getFarmDetails(UUID farmId);

    FarmListResponse getAllFarms();

    UserResponse updateUser(UUID userId, UpdateUserRequest request, String requesterRole);

    void changePassword(UUID userId, ChangePasswordRequest request);

    UserResponse updateSubUserByMaster(UUID masterFarmId, UUID subUserId, UpdateUserRequest request);

    UserResponse updateUserByAdmin(UUID userId, UpdateUserRequest request);

    void deleteUserByAdmin(UUID userId);

    void deleteSubUserByMaster(UUID masterFarmId, UUID subUserId);

    void deleteFarmByAdmin(UUID farmId);

    int deleteAllSubUsers();

    void deleteOwnAccount(UUID userId, String confirmationPhrase);

    ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request);

    void resetPassword(ResetPasswordRequest request);

    void logout(String authHeader);
}