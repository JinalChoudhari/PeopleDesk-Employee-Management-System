package com.peopledesk.employee;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.auth.PasswordService;
import com.peopledesk.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** "My profile": own details, own password and employee photos (own photo, or any photo for Admin/HR). */
@Controller
@RequiredArgsConstructor
public class ProfileController {

    private final EmployeeService employeeService;
    private final PhotoStorageService photos;
    private final PasswordService passwordService;

    @GetMapping("/profile")
    public String view(@AuthenticationPrincipal AppUserDetails me, Model model) {
        if (me.getEmployeeId() != null) model.addAttribute("employee", employeeService.get(me.getEmployeeId()));
        return "profile/view";
    }

    @PostMapping("/profile")
    public String update(@AuthenticationPrincipal AppUserDetails me,
                         @RequestParam(required = false) String mobile,
                         @RequestParam(required = false) String address,
                         @RequestParam(value = "photo", required = false) MultipartFile photo,
                         RedirectAttributes ra) {
        if (me.getEmployeeId() == null) throw new BusinessException("Your account has no employee profile to update.");
        employeeService.updateOwnProfile(me.getId(), me.getEmployeeId(), mobile, address, photo);
        ra.addFlashAttribute("success", "Profile updated.");
        return "redirect:/profile";
    }

    @GetMapping("/profile/password")
    public String passwordForm() {
        return "profile/password";
    }

    @PostMapping("/profile/password")
    public String changePassword(@AuthenticationPrincipal AppUserDetails me,
                                 @RequestParam String currentPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes ra) {
        if (!newPassword.equals(confirmPassword)) throw new BusinessException("The two new passwords do not match.");
        passwordService.changePassword(me, currentPassword, newPassword);
        ra.addFlashAttribute("success", "Password changed.");
        return "redirect:/dashboard";
    }

    @GetMapping("/photos/{employeeId}")
    @ResponseBody
    public ResponseEntity<Resource> photo(@PathVariable Long employeeId, @AuthenticationPrincipal AppUserDetails me) {
        if (!me.isAdminOrHr() && !employeeId.equals(me.getEmployeeId())) {
            throw new AccessDeniedException("You can only view your own photo.");
        }
        Employee e = employeeService.get(employeeId);
        if (e.getPhotoPath() == null) return ResponseEntity.notFound().build();
        MediaType type = PhotoStorageService.isPng(e.getPhotoPath()) ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type)
                .cacheControl(CacheControl.noCache().cachePrivate())
                .body(photos.load(e.getPhotoPath()));
    }
}
