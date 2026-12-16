using RabbitMQ.Client;
using RabbitMQ.Client.Events;

namespace Provisioner.Libraries
{
    public interface IAmqpWrapper
    {
        void SendMessage(string queueName, byte[] body);
        (IConnection, EventingBasicConsumer) Consume(string queueName);
    }
}
