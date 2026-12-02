# Workflow: the same onboarding flow as a Dapr Workflow

The code is in
[`party-api/.../workflow`](../party-api/src/main/java/com/singtel/demo/party/workflow) and runs
on the same stack (`dapr run -f dapr.yaml`).

**What it shows:** a long-running business process as plain Java, which survives restarts
and can wait days for a customer.

**The process.** Onboarding creates the account (the same steps as [demo 1](../demos/1-before-and-after/README.md)), then waits for
the customer to click the verification link in their email. If they click it, the account
becomes `validated`. If they don't click in time, the workflow undoes its own work: it
deletes the login and the person and marks the account `closed`.

**The code.** Open
[`NewPartyCreateAccountWorkflow.java`](../party-api/src/main/java/com/singtel/demo/party/workflow/NewPartyCreateAccountWorkflow.java).
It reads top to bottom like the process above. Each `callActivity` is one step (one class
in the `workflow` folder). Dapr saves progress after every step, so if `party-api`
restarts halfway, the workflow continues from the last completed step instead of starting
over. `waitForExternalEvent` pauses the workflow until the customer verifies or the
timeout runs out. A paused workflow uses no thread.

The CLI drives the workflow; the dashboard shows what it's doing.

**Step 1. Open the dashboard's Workflows tab.** Each run appears there with its steps.

**Step 2. Start a run from the Dapr CLI.**

```bash
WF=com.singtel.demo.party.workflow.NewPartyCreateAccountWorkflow

dapr workflow run $WF -a party-api -i IND-jane -x '{"individual":{"id":"IND-jane","givenName":"Jane","familyName":"Tan","status":"initialized","contactMedium":[{"mediumType":"email","emailAddress":"jane.tan@example.com"}]},"verifyWithinSeconds":86400}'
```

`-a party-api` is the app that hosts the workflow, `-i IND-jane` is the instance ID (we use
the customer ID, so it's easy to find later), and `-x` is the input: the customer, and one
day to verify.

**Step 3. Look at it.**

```bash
dapr workflow list -a party-api
```

**What you see:** `IND-jane` is `RUNNING` with status "waiting for email verification".
The account steps finished in under a second; now it's waiting for the customer.

```bash
dapr workflow history IND-jane -a party-api
```

**What you see:** every step that ran, in order, with timings.

In the dashboard, click `IND-jane` in **Workflows**. The same run: `RUNNING`, the input,
the custom status "waiting for email verification", and the event history with each
activity and how long it took. The last event is `TimerCreated`: the workflow is waiting.

![Workflow detail for IND-jane: running, waiting for email verification](dashboard/d7-workflow-waiting.png)

**Step 4. Restart everything. The workflow survives.** Stop all three apps and their
sidecars, then start them again:

```bash
dapr stop -f dapr.yaml
dapr run -f dapr.yaml
dapr workflow list -a party-api
```

**What you see:** `IND-jane` is still `RUNNING`, still "waiting for email verification".
Nothing was kept in memory: Dapr saved the workflow's progress after every step, and on
startup it picked up from the last checkpoint. When you finish it in step 6, the history
shows that the account steps did not run again. In the dashboard, `IND-jane` is still in
**Workflows**, with the same history.

**Step 5. Pause and resume it.**

```bash
dapr workflow suspend IND-jane -a party-api
dapr workflow resume IND-jane -a party-api
```

Operators can pause a workflow, for example while a downstream system is down, and
resume it later. It continues where it stopped.

**Step 6. The customer clicks the link.**

```bash
dapr workflow raise-event IND-jane/EmailVerified -a party-api
dapr workflow list -a party-api
```

`raise-event` sends the `EmailVerified` event the workflow is waiting for. In production,
the link in the email calls `POST /tmf-api/partyManagement/v5/individual/{id}/verifyEmail`,
which does the same thing.

**What you see:** `IND-jane` is `COMPLETED` with status "validated". The dashboard page
updates by itself.

**Step 7. The customer never clicks.** Start a run with 20 seconds to verify:

```bash
dapr workflow run $WF -a party-api -i IND-ahmad -x '{"individual":{"id":"IND-ahmad","givenName":"Ahmad","familyName":"Ismail","status":"initialized","contactMedium":[{"mediumType":"email","emailAddress":"ahmad@example.com"}]},"verifyWithinSeconds":20}'
```

Wait 20 seconds, then run `dapr workflow list -a party-api`.

**What you see:** `IND-ahmad` is `COMPLETED` with status "closed". In the dashboard, open
`IND-ahmad`: the timer fired after 20 seconds, then `DeleteIdentityActivity` and
`DeletePersonActivity` ran. The workflow cleaned up after itself.

![IND-ahmad event history: timer fired after 20s, then the delete activities](dashboard/d7-workflow-rollback.png)

The **Workflows** list now shows both runs completed:

![Workflows list: IND-ahmad and IND-jane completed](dashboard/d7-workflows-list.png)

**Cleaning up.** To stop a run and remove its history:

```bash
dapr workflow terminate IND-jane -a party-api
dapr workflow purge IND-jane -a party-api
```

The same workflow also starts from the REST API with
`POST /tmf-api/partyManagement/v5/individual?mode=workflow` (see [`requests.http`](../requests.http)).
