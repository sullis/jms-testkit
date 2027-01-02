package jmstestkit

import java.util.concurrent.atomic.AtomicInteger

import javax.naming.Context
import org.apache.activemq.artemis.api.core.{ActiveMQException, ActiveMQExceptionType, RoutingType}
import org.apache.activemq.artemis.core.config.impl.ConfigurationImpl
import org.apache.activemq.artemis.core.server.{ActiveMQServer, ActiveMQServers}
import org.apache.activemq.artemis.jms.client.{ActiveMQJMSConnectionFactory, ActiveMQQueueConnectionFactory, ActiveMQTopicConnectionFactory}
import org.apache.activemq.artemis.jndi.ActiveMQInitialContextFactory

import scala.collection.JavaConverters._
import scala.util.Try

class JmsBroker(val service: ActiveMQServer, val serverId: Int) {
  checkState()

  def isStarted: Boolean = service.getState == ActiveMQServer.SERVER_STATE.STARTED
  def isStopped: Boolean = service.getState == ActiveMQServer.SERVER_STATE.STOPPED

  def brokerUri: String = s"vm://${serverId}"

  def closeClientConnections(): Unit = {
    val remoting = service.getRemotingService
    for (clientConn <- remoting.getConnections.asScala) {
      Try {
        remoting.removeConnection(clientConn.getID)
        clientConn.fail(new ActiveMQException(ActiveMQExceptionType.DISCONNECTED, "Connection closed by jms-testkit"))
      }
    }
  }

  def clientConnectionCount: Int = {
    checkState()
    service.getConnectionCount
  }

  def createQueueConnectionFactory: javax.jms.QueueConnectionFactory = {
    checkState()
    new ActiveMQQueueConnectionFactory(brokerUri)
  }

  def createTopicConnectionFactory: javax.jms.TopicConnectionFactory = {
    checkState()
    new ActiveMQTopicConnectionFactory(brokerUri)
  }

  def createConnectionFactory: javax.jms.ConnectionFactory = {
    checkState()
    new ActiveMQJMSConnectionFactory(brokerUri)
  }

  def createJndiEnvironment: java.util.Hashtable[String, String] = {
    val env = new java.util.Hashtable[String, String]()
    env.put(Context.PROVIDER_URL, brokerUri)
    env.put(Context.INITIAL_CONTEXT_FACTORY, classOf[ActiveMQInitialContextFactory].getName)
    val managementAddress = service.getConfiguration.getManagementAddress
    for {
      address <- service.getPostOffice.getAddresses.asScala
      if address != managementAddress
      info = service.getAddressInfo(address)
      if info != null && !info.isInternal
    } {
      val name = address.toString
      val routingTypes = info.getRoutingTypes
      if (routingTypes.contains(RoutingType.ANYCAST)) {
        env.put("queue." + name, name)
      } else if (routingTypes.contains(RoutingType.MULTICAST)) {
        env.put("topic." + name, name)
      }
    }
    env
  }

  def createJndiContext: javax.naming.Context = {
    val factory = new ActiveMQInitialContextFactory
    factory.getInitialContext(createJndiEnvironment)
  }

  /**
   * Starts the broker. The `force` parameter is retained for source
   * compatibility with earlier versions and is ignored.
   */
  def start(force: Boolean = true): Unit = {
    if (!isStarted) {
      service.start()
    }
  }

  def restart(): Unit = {
    stop()
    start(force = true)
  }

  def stop(): Unit = service.stop()

  override def toString(): String = {
    getClass.getSimpleName + s"[${brokerUri}]"
  }

  private def checkState(): Unit = {
    service.getState match {
      case ActiveMQServer.SERVER_STATE.STOPPED => throw new IllegalStateException("Broker is stopped")
      case ActiveMQServer.SERVER_STATE.STOPPING => throw new IllegalStateException("Broker is stopping")
      case _ => ()
    }
  }
}

object JmsBroker {
  // in-VM acceptor ids must be integers, unique within the JVM
  private val nextServerId = new AtomicInteger(0)

  def apply(): JmsBroker = {
    val serverId = nextServerId.incrementAndGet()
    val config = new ConfigurationImpl()
      .setName("jms-testkit-" + serverId)
      .setPersistenceEnabled(false)
      .setJMXManagementEnabled(false)
      .setSecurityEnabled(false)
      .addAcceptorConfiguration("in-vm", s"vm://${serverId}")

    val server = ActiveMQServers.newActiveMQServer(config, false)
    server.start()
    new JmsBroker(server, serverId)
  }
}
