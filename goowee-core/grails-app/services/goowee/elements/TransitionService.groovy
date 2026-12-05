/*
 * Copyright 2021 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package goowee.elements

import goowee.elements.core.Transition
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import jakarta.inject.Inject
import org.springframework.messaging.simp.SimpMessagingTemplate

/**
 * Creates transitions and sends their commands to subscribed channels or individual users.
 *
 * @author Gianluca Sartori
 */

@Slf4j
@CompileStatic
class TransitionService {

    @Inject
    SimpMessagingTemplate brokerMessagingTemplate

    List<String> channels = []

    /**
     * Creates a transition for collecting commands to be sent to a client.
     *
     * @return a new transition
     */
    Transition createTransition() {
        return new Transition()
    }

    /**
     * Adds a channel to the list of subscribed channels.
     *
     * @param channel the channel to subscribe to
     */
    void subscribe(String channel) {
        channels.add(channel)
    }

    /**
     * Publishes a transition's commands to a tenant channel.
     *
     * @param tenantId the tenant whose channel receives the transition
     * @param channel the channel to publish to
     * @param t the transition containing the commands to send
     */
    void publish(String tenantId, String channel, Transition t) {
        String destination = "/queue/tenant/${tenantId}/channel/${channel}"
        brokerMessagingTemplate.convertAndSend(destination, t.commandsAsJSON)
    }

    /**
     * Sends a transition's commands to a specific user within a tenant.
     *
     * @param tenantId the tenant the user belongs to
     * @param username the user who receives the transition
     * @param t the transition containing the commands to send
     */
    void send(String tenantId, String username, Transition t) {
        String destination = "/queue/tenant/${tenantId}/username/${username}"
        brokerMessagingTemplate.convertAndSend(destination, t.commandsAsJSON)
    }

}
