package core

import dev.guardrail.{ Context, TagsBehaviour }
import dev.guardrail.generators.ScalaVersion
import dev.guardrail.generators.Servers
import dev.guardrail.generators.scala.ScalaGeneratorMappings.scalaInterpreter
import dev.guardrail.generators.scala.ScalaLanguage
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers
import support.SwaggerSpecRunner

class PackageFromTagsSanitizationTest extends AnyFunSuite with Matchers with SwaggerSpecRunner {

  val spec: String = s"""
    |swagger: '2.0'
    |host: localhost:1234
    |paths:
    |  /order:
    |    get:
    |      tags: [Order Management APIs]
    |      operationId: getOrder
    |      responses:
    |        '200':
    |          description: successful operation
    |  /store:
    |    get:
    |      tags: [store]
    |      operationId: getStore
    |      responses:
    |        '200':
    |          description: successful operation
    |""".stripMargin

  private def servers(context: Context): Servers[ScalaLanguage] = {
    val (_, _, srv) = runSwaggerSpec(scalaInterpreter)(spec)(context, "akka-http")
    srv
  }

  test("PackageFromTags uses tags verbatim on Scala 2 for compatibility with existing consumers") {
    val srv   = servers(Context.empty.withTagsBehaviour(TagsBehaviour.PackageFromTags))
    val byPkg = srv.servers.map(server => server.pkg -> server).toMap

    byPkg.keySet should contain(List("Order Management APIs"))
    byPkg.keySet should contain(List("store"))
    byPkg(List("Order Management APIs")).handlerDefinition.syntax should include("OrderManagementApIsHandler")
  }

  test("PackageFromTags derives valid package segments from prose tags on Scala 3 without changing class names") {
    val srv = servers(
      Context.empty.withTagsBehaviour(TagsBehaviour.PackageFromTags).withScalaVersion(ScalaVersion.Scala3)
    )
    val byPkg = srv.servers.map(server => server.pkg -> server).toMap

    // Prose tag: package segment is a valid identifier (no spaces), class names keep their historical form
    byPkg.keySet should contain(List("orderManagementApIs"))
    val proseServer = byPkg(List("orderManagementApIs"))
    proseServer.handlerDefinition.syntax should include("OrderManagementApIsHandler")
    proseServer.serverDefinitions.map(_.syntax).mkString should include("OrderManagementApIsResource")

    // Already-clean lowercase tag: unchanged
    byPkg.keySet should contain(List("store"))
    byPkg(List("store")).handlerDefinition.syntax should include("StoreHandler")
  }
}
