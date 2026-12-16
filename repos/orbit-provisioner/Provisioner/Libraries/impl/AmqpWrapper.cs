using RabbitMQ.Client;
using RabbitMQ.Client.Events;

namespace Provisioner.Libraries.impl
{
    public class AmqpWrapper(ISettings settings, ILogger<AmqpWrapper> logger) : IAmqpWrapper
    {
        public void SendMessage(string queueName, byte[] body)
        {
            logger.LogDebug("Publishing message to the channel: {QueueName}", queueName);
            if (string.IsNullOrEmpty(settings.AmqpUrl))
            {
                logger.LogError("Failed to connect to RabbitMQ. Amqp url is not set.");
                throw new ApplicationException(
                    "Failed to connect to RabbitMQ. Amqp url is not set."
                );
            }

            var factory = new ConnectionFactory { Uri = new Uri(settings.AmqpUrl) };

            using var connection = factory.CreateConnection();
            using var channel = connection.CreateModel();

            channel.QueueDeclare(
                queue: queueName,
                durable: false,
                exclusive: false,
                autoDelete: false,
                arguments: null
            );

            channel.BasicPublish(
                exchange: "",
                routingKey: queueName,
                basicProperties: null,
                body: body
            );
        }

        public (IConnection, EventingBasicConsumer) Consume(string queueName)
        {
            logger.LogDebug("Consuming message from the channel: {QueueName}", queueName);
            if (string.IsNullOrEmpty(settings.AmqpUrl))
            {
                logger.LogError("Failed to connect to RabbitMQ. Amqp url is not set.");
                throw new ApplicationException(
                    "Failed to connect to RabbitMQ. Amqp url is not set."
                );
            }

            var factory = new ConnectionFactory { Uri = new Uri(settings.AmqpUrl) };

            var connection = factory.CreateConnection();
            try
            {
                var channel = connection.CreateModel();

                channel.QueueDeclare(
                    queue: queueName,
                    durable: false,
                    exclusive: false,
                    autoDelete: false,
                    arguments: null
                );

                var consumer = new EventingBasicConsumer(channel);

                return (connection, consumer);
            }
            catch
            {
                connection.Dispose();
                throw;
            }
        }
    }
}
