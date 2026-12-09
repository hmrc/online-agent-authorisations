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

import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{times, verify, when}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.mockito.MockitoSugar
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}
import uk.gov.hmrc.onlineagentauthorisations.connectors.OaaExbConnector
import uk.gov.hmrc.onlineagentauthorisations.models.{AddItemRequest, AddItemResponse, AgentListCounts, AuthRequestItem, GetItemsRequest, GetItemsResponse}

import scala.concurrent.Future

class AgentListsServiceSpec extends AnyFreeSpec with Matchers with ScalaFutures with MockitoSugar {

  private implicit val hc: HeaderCarrier = HeaderCarrier()

  "AgentListsService" - {

    "countAgentLists" - {

      "must delegate to the connector and return the counts" in {
        val connector = mock[OaaExbConnector]
        when(connector.countAgentLists(eqTo("AGENTCODE1"))(any[HeaderCarrier]))
          .thenReturn(Future.successful(AgentListCounts(2, 3)))

        new AgentListsService(connector).countAgentLists("AGENTCODE1").futureValue mustBe AgentListCounts(2, 3)

        verify(connector, times(1)).countAgentLists(eqTo("AGENTCODE1"))(any[HeaderCarrier])
      }

      "must propagate a failure from the connector" in {
        val connector = mock[OaaExbConnector]
        when(connector.countAgentLists(any[String])(any[HeaderCarrier]))
          .thenReturn(Future.failed(UpstreamErrorResponse("boom", 500)))

        new AgentListsService(connector).countAgentLists("AGENTCODE1").failed.futureValue mustBe an[UpstreamErrorResponse]
      }
    }

    "getItems" - {

      val request  = GetItemsRequest("AGENTCODE1", 1, 0, 30)
      val response = GetItemsResponse(2, Seq(AuthRequestItem(42, "SA", 1)))

      "must delegate to the connector and return the page" in {
        val connector = mock[OaaExbConnector]
        when(connector.getItems(eqTo(request))(any[HeaderCarrier])).thenReturn(Future.successful(response))

        new AgentListsService(connector).getItems(request).futureValue mustBe response

        verify(connector, times(1)).getItems(eqTo(request))(any[HeaderCarrier])
      }

      "must propagate a failure from the connector" in {
        val connector = mock[OaaExbConnector]
        when(connector.getItems(any[GetItemsRequest])(any[HeaderCarrier]))
          .thenReturn(Future.failed(UpstreamErrorResponse("boom", 500)))

        new AgentListsService(connector).getItems(request).failed.futureValue mustBe an[UpstreamErrorResponse]
      }
    }

    "addItem" - {

      val request = AddItemRequest(
        "SA0001", "SA", Some("Joe SA"), 1, "AGENTCODE1", "UTR^1897676568|NINO^|POSTCODE^TF3 4ER|ABROADSIGNAL^N|",
        "", "", None, 0, None, None, Some("test@example.com"), None, "cred-123"
      )

      "must delegate to the connector and return the new request's ID" in {
        val connector = mock[OaaExbConnector]
        when(connector.addItem(eqTo(request))(any[HeaderCarrier])).thenReturn(Future.successful(AddItemResponse(42)))

        new AgentListsService(connector).addItem(request).futureValue mustBe AddItemResponse(42)

        verify(connector, times(1)).addItem(eqTo(request))(any[HeaderCarrier])
      }

      "must pass on -1 for a duplicate" in {
        val connector = mock[OaaExbConnector]
        when(connector.addItem(any[AddItemRequest])(any[HeaderCarrier])).thenReturn(Future.successful(AddItemResponse(-1)))

        new AgentListsService(connector).addItem(request).futureValue mustBe AddItemResponse(-1)
      }

      "must propagate a failure from the connector" in {
        val connector = mock[OaaExbConnector]
        when(connector.addItem(any[AddItemRequest])(any[HeaderCarrier]))
          .thenReturn(Future.failed(UpstreamErrorResponse("boom", 500)))

        new AgentListsService(connector).addItem(request).failed.futureValue mustBe an[UpstreamErrorResponse]
      }
    }
  }
}
