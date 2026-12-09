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

package uk.gov.hmrc.onlineagentauthorisations.service

import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.onlineagentauthorisations.connectors.OaaExbConnector
import uk.gov.hmrc.onlineagentauthorisations.models.{AddItemRequest, AddItemResponse, AgentListCounts, GetItemsRequest, GetItemsResponse}

import javax.inject.{Inject, Singleton}
import scala.concurrent.Future

@Singleton
class AgentListsService @Inject()(oaaExb: OaaExbConnector) {

  def countAgentLists(agentCode: String)(implicit hc: HeaderCarrier): Future[AgentListCounts] =
    oaaExb.countAgentLists(agentCode)

  def getItems(request: GetItemsRequest)(implicit hc: HeaderCarrier): Future[GetItemsResponse] =
    oaaExb.getItems(request)

  def addItem(request: AddItemRequest)(implicit hc: HeaderCarrier): Future[AddItemResponse] =
    oaaExb.addItem(request)
}
