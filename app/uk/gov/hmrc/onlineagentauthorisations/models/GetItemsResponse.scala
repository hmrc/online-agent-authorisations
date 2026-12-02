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

import play.api.libs.json.{Json, OFormat}

/** One authorisation request in a get-items page. */
case class AuthRequestItem(authReqId: Long, service: String, status: Int)

object AuthRequestItem {
  implicit val format: OFormat[AuthRequestItem] = Json.format[AuthRequestItem]
}

/** A page of authorisation requests, with the total number the agent has in that status. */
case class GetItemsResponse(totalItems: Int, requests: Seq[AuthRequestItem])

object GetItemsResponse {
  implicit val format: OFormat[GetItemsResponse] = Json.format[GetItemsResponse]
}
