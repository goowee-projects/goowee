---
name: goowee-developer
description: |
  Expert knowledge for developing Goowee full-stack applications using Groovy and Grails.
  Covers architecture, UI (Goowee), business logic, security, and advanced features.
  Use this skill when building or modifying Goowee applications, UI components, services, or system configuration.
version: 1.0.0
tags:
  - groovy
  - grails
  - goowee
  - fullstack
  - enterprise
  - backend
  - low-code
---

# Goowee Developer Skill

## When to use this skill
Use this skill when the task involves:
- Initializing or modifying a Goowee application
- Designing UI in Grails Controllers with Goowee Elements (ContentTable, ContentForm, etc.)
- Implementing business logic in Grails Services (using Grails Data (GORM), Web Services calls or SQL queries with direct Connection Sources)
- Configuring security (Spring Security / roles / permissions)

---

## Initialize the application
- [ ] If the application is not initialized, just because you've been called, initialize it.
- [ ] Execute the `application-initialization` reference.

## Run the application
- [ ] After creating the application follow the `run` reference.

## Tenant and application properties
- [ ] Whenever code calls a setter on `TenantPropertyService` or `ApplicationPropertyService`, add a description for the property to every supported `goowee-core` i18n bundle. Use `tenant.property.<PROPERTY_NAME>` for tenant properties and `application.property.<PROPERTY_NAME>` for application properties. Follow the `i18n` reference.

## Features
- [ ] Follow the `features` reference.
- [ ] IMPORTANT: Verify with the Compliance Checklist and correct if needed

## Create a CRUD
To create a CRUD, create the following:
- [ ] Create a domain class.
- [ ] Create a service.
- [ ] Create a controller.
- [ ] Create some random test records in the `TenantDevInstallService.install()` method.

## Create a Domain Class
- [ ] Follow the `domain-classes` reference.
- [ ] If the domain class uses `Money` or `Quantity` properties, follow the `types` reference.
- [ ] IMPORTANT: Verify with the Compliance Checklist and correct if needed

## Create a Service
- [ ] Follow the `services` reference.
- [ ] IMPORTANT: Verify with the Compliance Checklist and correct if needed

## Create a Controller
- [ ] Follow the `controllers` reference.
- [ ] Follow the `i18n` reference.
- [ ] For domain properties typed `Money` or `Quantity` that appear in a form, use `MoneyField` or `QuantityField`, respectively.
- [ ] IMPORTANT: Verify with the Compliance Checklist and correct if needed

### Contents
- [ ] Follow the `contents` reference.
- [ ] Follow the `i18n` reference when adding or changing translated text.
- [ ] IMPORTANT: Verify with the Compliance Checklist and correct if needed

### Components
- [ ] Follow the `components` reference.
- [ ] Follow the `i18n` reference.
- [ ] IMPORTANT: Verify with the Compliance Checklist and correct if needed

### Controls
- [ ] Follow the `controls` reference.
- [ ] Follow the `i18n` reference.
- [ ] IMPORTANT: Verify with the Compliance Checklist and correct if needed

### Events & Actions
- [ ] Follow the `events` reference.
- [ ] Refer to the `components` and `controls` references to implement available events
- [ ] IMPORTANT: Verify with the Compliance Checklist and correct if needed

---

## Compliance Checklist
Verify each of the following steps before proceeding:

- [ ] Format code following the specific template code style and the general `coding-style` reference
- [ ] Verify that all relevant references are followed
