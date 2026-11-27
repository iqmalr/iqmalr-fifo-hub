package com.iqmalr.iqmalrfifohub.entity;

import com.iqmalr.iqmalrfifohub.constant.DbBash;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Setter
@Getter
@Entity
@Table(name = DbBash.USER_ACCOUNT)
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserAccount implements UserDetails {
    @Id
    @GeneratedValue( strategy = GenerationType.UUID)
    private String id;
    @Column( unique = true, nullable = false, length = 50)
    private String username;
    @Column( nullable = false)
    private String password;
    @Enumerated(EnumType.STRING)
    @Column( nullable = false)
    private UserRole role;
    @CreationTimestamp
    private LocalDateTime createdAt;
    @UpdateTimestamp
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities(){
        List<UserRole> myRole=List.of(role);
        return myRole.stream().map(userRole -> new SimpleGrantedAuthority(userRole.name())).toList();
    }
}

