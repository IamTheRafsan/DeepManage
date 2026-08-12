package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Repository.TenantAwareJpaRepository;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * <p>The {@code repositoryBaseClass} below is load-bearing for tenant isolation
 * and must not be removed. Hibernate's {@code @TenantId} does not filter
 * {@code EntityManager.find()}, which is what Spring Data's {@code findById},
 * {@code existsById}, {@code getReferenceById} and {@code delete} are built on.
 * {@link TenantAwareJpaRepository} replaces those with tenant-scoped criteria
 * queries, making the ~160 existing call sites safe without editing them, and
 * any call site written from now on safe by default.
 *
 * <p>Removing this annotation compiles cleanly, starts cleanly, and silently
 * lets one business read another's records by id. The isolation tests exist to
 * catch exactly that.
 */
@SpringBootApplication
@EnableJpaRepositories(repositoryBaseClass = TenantAwareJpaRepository.class)
public class DeepManageApplication {

	public static void main(String[] args) {

        SpringApplication.run(DeepManageApplication.class,args);

	}
}
