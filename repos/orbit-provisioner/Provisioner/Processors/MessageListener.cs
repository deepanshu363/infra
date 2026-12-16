using System.Diagnostics;
using System.Text.Json;
using Provisioner.Libraries;
using Provisioner.Models.Operations;
using RabbitMQ.Client;

namespace Provisioner.Processors
{
    /// <summary>
    /// Generic managed background service that will listen for
    /// and processes messages using the processor.
    /// </summary>
    /// <typeparam name="T">The type of message in the queue</typeparam>
    /// <typeparam name="P">The type of processor to use</typeparam>
    /// <param name="amqp">The amqp wrapper</param>
    /// <param name="processor">The message processor</param>
    /// <param name="logger">The logger</param>
    public class MessageListener<T, P>(
        IAmqpWrapper amqp,
        P processor,
        ILogger<MessageListener<T, P>> logger
    ) : BackgroundService
        where T : WithTrace
        where P : IProcessor<T>
    {
        /// <summary>
        /// A list of connections.
        /// </summary>
        private readonly List<IConnection> connections = [];

        /// <summary>
        /// FIXME: This method is only here for backwards compatibility with some old code and should be
        /// removed as soon as we are able to execute the tests without depending on it.
        /// </summary>
        /// <param name="cancellationToken">The graceful shutdown cancellation token, that FIXME we will ignore</param>
        public async Task Run(CancellationToken cancellationToken) =>
            await ExecuteAsync(cancellationToken);

        /// <summary>
        /// Entry point into the managed background service
        /// </summary>
        /// <param name="cancellationToken">The cancellation token for clean shutdowns</param>
        /// <returns>A task that will never complete</returns>
        protected override async Task ExecuteAsync(CancellationToken cancellationToken)
        {
            logger.LogInformation(
                "Starting consumer for queue '{QueueName}'.",
                processor.QueueName
            );
            while (!cancellationToken.IsCancellationRequested)
            {
                try
                {
                    var (connection, consumer) = amqp.Consume(processor.QueueName);
                    var connectionDead = new TaskCompletionSource();
                    cancellationToken.Register(() => connectionDead.TrySetResult());
                    connection.ConnectionShutdown += (s, e) => connectionDead.TrySetResult();
                    consumer.Received += async (model, ea) =>
                        await ProcessMessageAsync(ea.Body.ToArray());
                    consumer.Model.BasicConsume(
                        queue: processor.QueueName,
                        autoAck: true,
                        consumer: consumer
                    );
                    await connectionDead.Task;
                }
                catch (Exception ex) when (!cancellationToken.IsCancellationRequested)
                {
                    logger.LogError(ex, "RabbitMQ connection issue. Retrying in 5 seconds...");
                    await Task.Delay(5000, cancellationToken);
                }
            }
        }

        /// <summary>
        /// Processes the raw message payload from the queue
        /// </summary>
        /// <param name="body">The raw byte array of the message body</param>
        /// <returns>A task representing the asynchronous message processing operation</returns>
        private async Task ProcessMessageAsync(byte[] body)
        {
            // FIXME: we should pass the cancellation token in here from the parent.
            using (
                logger.BeginScope(
                    new Dictionary<string, object> { ["queue"] = processor.QueueName }
                )
            )
            {
                try
                {
                    logger.LogDebug(
                        "Received message on queue '{QueueName}'.",
                        processor.QueueName
                    );
                    var payload = JsonSerializer.Deserialize<T>(body);
                    if (payload != null)
                    {
                        using (
                            logger.BeginScope(
                                new Dictionary<string, object>
                                {
                                    ["@Data"] = payload,
                                    ["requestId"] = payload.RequestId,
                                }
                            )
                        )
                        {
                            await processor.Action(payload);
                        }
                    }
                    else
                    {
                        logger.LogWarning("Received empty message.");
                    }
                }
                catch (Exception ex)
                {
                    logger.LogError(ex, "Failed to process message.");
                }
            }
        }
    }
}
