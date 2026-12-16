using Microsoft.Extensions.Logging;
using Provisioner.Libraries;
using Provisioner.Libraries.impl;

namespace ProvisionerTests.Libraries
{
    public class AmqpWrapperTest
    {
        [Test]
        public void TestSendMessage_AmqpUrlIsNotSet()
        {
            var mocker = new AutoSubstitute();
            var wrapper = mocker.CreateInstance<AmqpWrapper>();
            var ex = Assert.Throws<ApplicationException>(() =>
                wrapper.SendMessage("queue", new byte[0])
            );
            Assert.AreEqual("Failed to connect to RabbitMQ. Amqp url is not set.", ex.Message);
        }

        [Test]
        public void TestConsume_AmqpUrlIsNotSet()
        {
            var mocker = new AutoSubstitute();
            var wrapper = mocker.CreateInstance<AmqpWrapper>();
            var ex = Assert.Throws<ApplicationException>(() => wrapper.Consume("queue"));
            Assert.AreEqual("Failed to connect to RabbitMQ. Amqp url is not set.", ex.Message);
        }
    }
}
