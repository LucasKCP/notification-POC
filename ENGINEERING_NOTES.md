# Engineering Notes

This note explains the main design choices in the current repository, what they solve, what they cost us, and what would still need work before calling the system fully production-ready.

The repo today includes:

- Spring Boot backend for auth, job intake, fan-out, delivery, retry, and reporting
- React admin console
- PostgreSQL for durable state
- RabbitMQ for background work
- Dockerfiles for backend and frontend
- full `docker-compose` stack
- health checks and a basic CI pipeline

The main idea is still straightforward: accept notification jobs quickly, push the heavy work into background processing, and keep enough detail to explain what happened for each send.

## 1. Architecture Decisions And Tradeoffs

### Keep delivery work out of the API request

The backend does not try to send notifications while the user is waiting on the HTTP response. It saves the job, creates follow-up work, and lets background workers handle the rest.

Reasons:

- API response time stays short
- provider issues do not immediately break job creation
- delivery can continue or recover independently of the admin workflow
- the system stores the accepted work before it talks to external providers

Tradeoffs:

- results are not immediate
- status becomes asynchronous
- the system is harder to reason about than a direct send-inside-request approach

### Use the outbox pattern before publishing to RabbitMQ

The backend stores an outbox row first and a publisher later releases that work to RabbitMQ. That is a deliberate safety step between "saved in the database" and "sent to the broker."

Reasons:

- it reduces the chance of losing work at the handoff point
- it gives operators something durable to inspect when work gets stuck
- it separates database acceptance from broker publishing

Tradeoffs:

- there is another table and scheduler to operate
- there is a short delay between job creation and queue publication
- the outbox can become a throughput bottleneck later if it is not tuned

### Break one job into many delivery tasks

The system expands a job into many `delivery_task` rows, one per user and channel. Attempts are stored separately in `delivery_attempt`.

Reasons:

- the system can show exactly what happened to each recipient
- retries can target failed tasks only
- partial success is easy to represent
- support and reporting are much better than with job-level status only

Tradeoffs:

- data volume grows quickly
- the database becomes the first serious scaling concern
- indexing, retention, and cleanup become important much sooner

### Separate queues and workers by channel

The repo has separate queues and listeners for `EMAIL`, `SMS`, and `PUSH`.

Reasons:

- each channel behaves differently
- one broken channel does not have to stall the others
- worker concurrency can be tuned per channel
- scaling can happen independently

Tradeoffs:

- more moving parts to configure
- more queues and worker behavior to monitor
- harder to guarantee identical timing across channels

### Fan out in pages instead of loading everything at once

The fan out step reads recipients in pages and creates delivery tasks in batches.

Reasons:

- memory usage stays bounded
- the application avoids trying to expand huge audiences in one shot
- the database read pattern is more controlled

Tradeoffs:

- large jobs take longer to fully expand
- the logic is more involved than a simple all-at-once implementation

### Retry only failures that may recover

The worker retries temporary failures and stops retrying permanent ones.

Reasons:

- the system does not waste effort on clearly bad destinations
- temporary provider issues can recover
- retry limits stop infinite loops

Tradeoffs:

- failure classification must be right
- retry timing needs tuning
- poor retry strategy can create load spikes

### Make tenant scope explicit

The backend requires `X-Tenant-Id` and checks it against the authenticated admin's allowed tenants.

Reasons:

- tenant choice is explicit on every request
- access control is easy to test

Tradeoffs:

- every client has to send the header correctly
- tenant discipline still has to continue beyond the controller layer

### Add production-style packaging and checks early

The repo now includes multi-stage Dockerfiles, a full `docker-compose` stack, actuator-based health checks, and a CI pipeline with build, test, lint, Docker build, and smoke test stages.

Reasons:

- the project is easier to run consistently
- deployment setup is closer to what a real environment needs
- health and smoke checks raise the floor on operational quality
- CI catches regressions earlier

Tradeoffs:

- more configuration has to be maintained
- the project now has operational code as well as product code
- CI and Docker config can drift if not kept in sync with the app

## 2. How The System Scales

The system scales by splitting work into stages instead of pushing everything through one synchronous path.

The flow is:

1. accept and save the job
2. store an outbox event
3. publish ready work to RabbitMQ
4. expand the audience into delivery tasks
5. process delivery tasks with channel-specific workers
6. record attempts and outcomes

### What already scales reasonably well

The current design supports growth better than a simple controller to provider flow because:

- API nodes can be replicated
- workers can be replicated
- email, SMS, and push can scale separately
- queues absorb short-term spikes
- recipient paging avoids one giant in-memory expansion

The repo also now includes a more production-style runtime setup:

- Docker packaging for backend and frontend
- compose orchestration for the full stack
- health checks for database, broker, backend, and frontend
- consumer concurrency and prefetch settings in app config

### Where scaling pressure will appear first

The first serious scaling limit is still the database.

Reasons:

- large jobs create many `delivery_task` rows
- retries create more `delivery_attempt` rows
- provider logs continue to grow
- reporting and status reads compete with writes

### What the current scaling story is missing

The repo scales better than before, but there are still obvious next steps:

- partition large tables by time
- use read replicas for reporting
- batch more writes where possible
- manage old data more aggressively
- scale workers based on queue age and backlog

### Multi-tenant scaling

The system is tenant-aware, but not yet strongly tenant-fair.

What it already has:

- explicit tenant scoping
- tenant-linked jobs and tasks
- tenant-linked delivery state

What it still needs:

- per-tenant fairness under shared load
- stronger request quotas
- more direct control over noisy-neighbor behavior
- better priority handling between traffic classes

## 3. Failure Scenarios Considered

The design clearly expects things to go wrong and tries to keep failures contained.

### Provider is slow or temporarily unavailable

Current behavior:

- attempts are recorded
- retryable failures move into retry state
- retries are delayed and bounded
- the API path remains separate from the provider call path

Reasons:

- job creation stays usable
- work is not immediately lost
- support can inspect what happened later

What is still missing:

- circuit breakers
- smarter retry timing
- backup provider routing

### Destination is invalid

Examples:

- bad email
- bad phone number
- stale push token

Current behavior:

- the failure is recorded
- the task does not keep retrying forever

Reasons:

- avoids wasted sends
- avoids wasted cost
- keeps failures meaningful

### Worker crashes mid-process

Current design support:

- tasks are locked before processing
- task identity is stable
- task state is stored durably

Remaining risk:

- duplicates are still possible in edge cases if an external provider accepts a request just before a local crash

### Backlog builds up

Examples:

- a very large campaign is submitted
- providers slow down
- workers drain more slowly than work arrives

Current design support:

- RabbitMQ buffers work
- channels are isolated
- workers can be scaled independently
- health checks now make it easier to see whether services are alive

What is still missing:

- stronger queue-age visibility
- autoscaling tied to backlog
- stronger fairness under tenant contention

### Retry storm

Examples:

- many temporary failures occur at once
- retries come due around the same time

Current design support:

- retries are bounded
- retries are delayed

What is still missing:

- jitter
- retry budgets
- provider-health-aware throttling

### Partial outage

Examples:

- SMS is failing but email is healthy
- one worker pool is unhealthy while others are still fine
- the frontend is up but the backend is not ready yet

Current design support:

- separate channel queues reduce blast radius
- health checks make readiness more visible
- compose and smoke tests now exercise a basic end-to-end startup path


## 4. Known Limitations

### Tenant fairness is still weaker than tenant scoping

The repo does a decent job of saying "which tenant owns this work," but not yet a strong job of saying "how do we prevent one tenant from dominating shared capacity?"

Why this matters:

- one large tenant could still create pressure for others
- shared infrastructure needs stronger noisy-neighbor controls

### Observability is better, but still not complete

The repo now has:

- health endpoints
- smoke tests
- CI stages
- more structured logging

But it still does not have:

- full metrics export
- dashboards
- alerting
- service targets
- incident runbooks

### Retry policy is still intentionally simple

The current retry model is readable and safe, but not yet tuned for more hostile real-world failure patterns.

Missing pieces:

- exponential backoff with jitter
- retry budgets
- better provider health controls

### Delivery ordering is not guaranteed

This system favors reliable background work over strict timing guarantees.

Why this matters:

- users may receive different channels at different times
- very large campaigns may complete unevenly

## 5. What Would Change In Production

The core shape of the system would stay the same. I would not replace the current architecture. I would harden and scale it.

### Infrastructure

Production would add:

- multiple backend instances
- managed or clustered RabbitMQ
- managed PostgreSQL with backups and replicas
- autoscaled worker pools
- clearer separation between environments

### Reliability controls

Production would add:

- dead-letter queues
- circuit breakers
- jittered retries
- retry budgets
- stronger provider failover handling

### Data strategy

Production would add:

- partitioned task and attempt tables
- archive jobs
- explicit retention rules
- read replicas for reporting traffic

### Operational visibility

Production would add:

- metrics for throughput, retries, failures, latency, and backlog
- dashboards by channel and by tenant
- alerting tied to queue age, retry growth, and provider error spikes
- tracing across the main processing stages

### Security and compliance

Production would add:

- stronger secret management
- fuller audit coverage
- consent and opt-out support
- email bounce and complaint handling
- tighter controls around tenant-sensitive operations

### Delivery and fairness controls

Production would add:

- per-tenant rate controls
- clearer priority rules between traffic classes
- better backlog management during incidents

## 6. What Parts Used AI Assistance

AI assistance was used in this work, but it did not replace reading the repo or making the final calls.

### What AI helped with

AI was helpful for:

- drafting and rewriting engineering notes
- organizing tradeoffs into clearer sections
- suggesting Docker, CI, and config structure
- speeding up routine documentation and setup work

### What still depended on engineering judgment

Human judgment was still needed for:

- deciding which design choices actually mattered in this codebase
- checking the write-up against what the repo now really contains
- deciding what to call a real improvement versus what is still only partial
- choosing what should be described as finished, basic, or missing

### What AI did not replace

AI did not replace:

- reading the code
- understanding the current flow of jobs, tasks, retries, and queue publishing
- verifying the backend lint and test path
- deciding whether the repo is honestly production-ready or only production-style
