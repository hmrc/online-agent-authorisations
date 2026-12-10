/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.onlineagentauthorisations.models

import play.api.libs.json.{Json, JsonConfiguration, OFormat, OptionHandlers}

/**
 * A new authorisation request for an agent.
 *
 * Optional fields are written as an explicit JSON `null` when empty, as oaa-exb expects every field to be present.
 *
 * @param irAgentRef   the agent's IR reference, e.g. SA0001
 * @param service      e.g. SA
 * @param agentOwnRef  the agent's own reference for the client
 * @param status       1 = unsubmitted
 * @param gwAgentId    the agent code of the signed-in agent
 * @param knownFacts   the client's known facts, e.g. `UTR^1897676568|NINO^|POSTCODE^TF3 4ER|ABROADSIGNAL^N|`
 * @param tryCount     how many times the client has tried the auth code
 * @param userId       the signed-in user's credential ID
 */
case class AddItemRequest(
                           irAgentRef: String,
                           service: String,
                           agentOwnRef: Option[String],
                           status: Int,
                           gwAgentId: String,
                           knownFacts: String,
                           clientName: String,
                           authCode: String,
                           expiryDate: Option[String],
                           tryCount: Int,
                           batchId: Option[String],
                           batchDate: Option[String],
                           emailAddress: Option[String],
                           channel: Option[String],
                           userId: String
                         )

object AddItemRequest {
  implicit val format: OFormat[AddItemRequest] =
    Json.configured(JsonConfiguration(optionHandlers = OptionHandlers.WritesNull)).format[AddItemRequest]
}
