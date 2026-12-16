using RabbitMQ.Client;

namespace RadarTests.Queue
{
    public class MessageQueueConnectionFactoryTest
    {
        [Test]
        public void FactoryTest()
        {
            var factory = Dependencies.GetInstance<IConnectionFactory>();
            Assert.AreEqual("amqp://guest_user:guest_password@rabbitmq.service:5672/%2F", factory.Uri.ToString());
        }
    }
}
