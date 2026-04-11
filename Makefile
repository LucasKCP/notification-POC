.PHONY: dev infra backend down logs ps

dev:
	docker compose up --build

infra:
	docker compose up -d postgres rabbitmq

backend:
	cd backend && ./gradlew bootRun

down:
	docker compose down

logs:
	docker compose logs -f

ps:
	docker compose ps
