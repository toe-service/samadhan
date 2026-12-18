package com.samadhan.config;

import com.samadhan.security.JwtAccessDeniedHandler;
import com.samadhan.security.JwtAuthenticationEntryPoint;
import com.samadhan.security.JwtAuthenticationFilter;
import com.samadhan.security.RateLimitFilter;
import com.samadhan.security.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    @Autowired
    private JwtAccessDeniedHandler jwtAccessDeniedHandler;

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private RateLimitFilter rateLimitFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Override
    public AuthenticationManager authenticationManagerBean() throws Exception {
        return super.authenticationManagerBean();
    }

    @Override
    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
        auth.userDetailsService(customUserDetailsService)
                .passwordEncoder(passwordEncoder());
    }

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
                .cors()
                .and()
                .csrf()
                .disable()
                .exceptionHandling()
                .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                .accessDeniedHandler(jwtAccessDeniedHandler)
                .and()
                .sessionManagement()
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
                .authorizeRequests()
                // Public endpoints
                .antMatchers("/gaadi-dikhao/status").permitAll()
                .antMatchers("/gaadi-dikhao/login").permitAll()
                .antMatchers("/gaadi-dikhao/verify-token").permitAll()
                .antMatchers(HttpMethod.GET, "/v1/app-config").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/admin/app-config").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/send-otp").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/user-otp-verify").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/user-register").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/transfervendor-login").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/admin-login").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/role-login").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/user-password/forgot").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/user-password/reset").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/driver-password/forgot").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/driver-password/reset").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/vehicle-password/forgot").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/vehicle-password/reset").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/vehicle-delete").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/refresh-token").permitAll()
                .antMatchers(HttpMethod.POST, "/v1/logout").permitAll()
                .antMatchers(HttpMethod.GET, "/location/search").permitAll()
                .antMatchers(HttpMethod.GET, "/location/source/search").permitAll()
                .antMatchers(HttpMethod.GET, "/location/latlong").permitAll()
                // Reverse geocode (lat/lng -> address) for "Use Current Location" — same
                // read-only, non-sensitive nature as the forward geocode above, and needed by
                // CreateTransfer/BookVehicle/HomeShifting on the vendor website, which are also
                // reachable as public, no-login customer-facing pages (see axiosConfig.js), not
                // just by logged-in vendors.
                .antMatchers(HttpMethod.GET, "/location").permitAll()
                .antMatchers(HttpMethod.GET, "/pay/bookVehicleCostList").permitAll()
                .antMatchers(HttpMethod.GET, "/pay/rideCostCalculation").permitAll()
                // Razorpay calls this server-to-server with no JWT — protected instead by its own
                // HMAC signature check (isValidWebhookSignature), same security model as every
                // other Razorpay callback in this app.
                .antMatchers(HttpMethod.POST, "/pay/webhook/razorpay").permitAll()
                // Not actually open to the public — gated by its own X-Admin-Key check
                // (PaymentController#reconcilePayment), same reasoning as the webhook above: this
                // isn't a vendor/user action, so requiring a vendor/user JWT doesn't fit it.
                .antMatchers(HttpMethod.POST, "/pay/admin/reconcile-payment").permitAll()
                .antMatchers(HttpMethod.POST, "/transfer/requestRideTransfer").permitAll()
                // Same reasoning as requestRideTransfer above: the "Get a Quote" form on the vendor
                // website's home page is a public, no-login customer-facing page.
                .antMatchers(HttpMethod.POST, "/lead/submitLead").permitAll()
                .antMatchers(HttpMethod.POST, "/transferVendor/register-vendor").permitAll()
                .antMatchers(HttpMethod.POST, "/transferVendor/password/forgot").permitAll()
                .antMatchers(HttpMethod.POST, "/transferVendor/password/reset").permitAll()
                .antMatchers(HttpMethod.GET, "/transferVendor/public-profile/**").permitAll()
                .antMatchers(HttpMethod.GET, "/vendor/available-rides").permitAll()
                .antMatchers(HttpMethod.GET, "/vendor/available-rides/postings").permitAll()
               // .antMatchers(HttpMethod.GET, "/transfer/rideCostCalculation").permitAll()
                .antMatchers("/health").permitAll()
                .antMatchers("/swagger-ui/**").permitAll()
                .antMatchers("/v3/api-docs/**").permitAll()
                // Protected endpoints
                .antMatchers("/v1/**").authenticated()
                .antMatchers("/ride/**").authenticated()
                .antMatchers("/vehicle/**").authenticated()
                .anyRequest().authenticated()
                .and()
                // Both anchored on the same well-known filter class (UsernamePasswordAuthentication-
                // Filter), not on each other — addFilterBefore(x, CustomFilter.class) throws a
                // NullPointerException unless CustomFilter.class already has a registered order,
                // which it won't if that registration hasn't happened yet earlier in this same
                // chain. Registering rateLimitFilter first and jwtAuthenticationFilter second, both
                // relative to this same anchor, relies on FilterComparator's stable sort to keep
                // rateLimitFilter ahead — equal-order filters keep their registration order, so it
                // still runs before auth even gets a chance to parse a JWT, covering permitAll
                // endpoints too, not just authenticated ones.
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
    }
}
