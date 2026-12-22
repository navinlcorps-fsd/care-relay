package com.carerelay;

import com.carerelay.repository.AppMetaRepository;
import com.carerelay.repository.AuditRepository;
import com.carerelay.repository.CareCircleRepository;
import com.carerelay.repository.CarePlanRepository;
import com.carerelay.repository.FollowUpRepository;
import com.carerelay.repository.MedicationHandoffRepository;
import com.carerelay.repository.PermissionRepository;
import com.carerelay.repository.PersonRepository;
import com.carerelay.service.AuditService;
import com.carerelay.service.AuthorizationService;
import com.carerelay.service.CarePlanService;
import com.carerelay.service.DemoDataService;
import com.carerelay.service.FollowUpService;
import com.carerelay.service.MedicationHandoffService;
import com.carerelay.service.OverviewService;
import com.carerelay.service.PersonService;
import com.carerelay.service.SessionContext;
import com.carerelay.util.DatabaseManager;

import java.nio.file.Path;

public class AppContainer {
    public final DatabaseManager db;
    public final SessionContext session;
    public final AppMetaRepository metaRepository;
    public final PersonRepository personRepository;
    public final CareCircleRepository careCircleRepository;
    public final CarePlanRepository carePlanRepository;
    public final MedicationHandoffRepository handoffRepository;
    public final FollowUpRepository followUpRepository;
    public final PermissionRepository permissionRepository;
    public final AuditRepository auditRepository;

    public final AuditService auditService;
    public final AuthorizationService authorizationService;
    public final PersonService personService;
    public final CarePlanService carePlanService;
    public final MedicationHandoffService handoffService;
    public final FollowUpService followUpService;
    public final OverviewService overviewService;
    public final DemoDataService demoDataService;

    public AppContainer() {
        this(DatabaseManager.defaultDbPath());
    }

    public AppContainer(Path dbPath) {
        this.db = new DatabaseManager(dbPath);
        this.db.initialize();
        this.session = new SessionContext();

        this.metaRepository = new AppMetaRepository(db);
        this.personRepository = new PersonRepository(db);
        this.careCircleRepository = new CareCircleRepository(db);
        this.carePlanRepository = new CarePlanRepository(db);
        this.handoffRepository = new MedicationHandoffRepository(db);
        this.followUpRepository = new FollowUpRepository(db);
        this.permissionRepository = new PermissionRepository(db);
        this.auditRepository = new AuditRepository(db);

        this.auditService = new AuditService(auditRepository);
        this.authorizationService = new AuthorizationService(db, permissionRepository, personRepository, auditService, session);
        this.auditService.configureAccess(authorizationService);
        this.personService = new PersonService(db, personRepository, careCircleRepository, authorizationService, auditService, session, carePlanRepository);
        this.carePlanService = new CarePlanService(db, carePlanRepository, careCircleRepository, personRepository, authorizationService, auditService, session);
        this.handoffService = new MedicationHandoffService(db, handoffRepository, personRepository, authorizationService, auditService, session);
        this.followUpService = new FollowUpService(db, followUpRepository, personRepository, authorizationService, auditService, session);
        this.overviewService = new OverviewService(personRepository, carePlanRepository, handoffRepository, followUpRepository, auditRepository, authorizationService, auditService);
        this.demoDataService = new DemoDataService(db, personRepository, careCircleRepository, carePlanRepository,
                handoffRepository, followUpRepository, authorizationService, auditService, metaRepository);
    }
}
