using System;
using System.Text;
using System.Text.Json;
using RabbitMQ.Client;
using RadarBackend.Models.Local.Provision.Messages;

namespace RadarBackend.Queue.impl
{
    /// <summary>
    /// Writes messages into the provisioner message queue
    /// </summary>
    /// <param name="provider"></param>
    public class MessageQueue(IMessageQueueConnectionProvider provider) : IMessageQueue
    {
        /// <summary>
        /// Write a message into an arbitrary queue
        /// </summary>
        /// <typeparam name="T">The type of message to write</typeparam>
        /// <param name="queueName">The name of the queue</param>
        /// <param name="message">The message to write into the queue</param>
        private async Task WriteMessageAsync<T>(string queueName, T message)
        {
            await using var connection = await provider.GetConnectionAsync();
            await using var channel = await connection.CreateChannelAsync();
            await channel.QueueDeclareAsync(queueName, false, false, false, null);
            var json = JsonSerializer.Serialize(message);
            var body = Encoding.UTF8.GetBytes(json);
            await channel.BasicPublishAsync(string.Empty, queueName, false, new BasicProperties(), body);
        }

        /// <summary>
        /// Write a message into the destroy queue
        /// </summary>
        /// <param name="requestId">The request id for log correlation</param>
        /// <param name="id">The server id</param>
        /// <param name="vmName">The vm name</param>
        public async Task DestroyServerAsync(string requestId, int id, string vmName) =>
            await WriteMessageAsync(
                "destroy",
                new OperationMessage
                {
                    RequestId = requestId,
                    Id = id,
                    VMName = vmName,
                }
            );

        /// <summary>
        /// Write a message into the destroy queue
        /// </summary>
        /// <param name="requestId">The request id for log correlation</param>
        /// <param name="id">The server id</param>
        /// <param name="vmName">The vm name</param>
        /// <param name="productName">The product name</param>
        /// <param name="productId">The product id</param>
        /// <param name="vmSize">The vm size</param>
        /// <param name="token">The radar authentication token</param>
        /// <param name="action">The name of the action</param>
        /// <param name="templateName">The template name</param>
        /// <param name="templateVersion">The template version</param>
        /// <param name="active">Whether provisioning an active or standby instance</param>
        public async Task ProvisionServerAsync(
            string requestId,
            int id,
            string vmName,
            string productName,
            int productId,
            string vmSize,
            string token,
            string action,
            string templateName,
            string templateVersion,
            bool active
        ) =>
            await WriteMessageAsync(
                "provision",
                new ProvisionMessage
                {
                    RequestId = requestId,
                    Id = id,
                    VMName = vmName,
                    ProductName = productName,
                    ProductId = productId,
                    VMSize = vmSize,
                    Token = token,
                    Action = action,
                    Name = templateName,
                    Version = templateVersion,
                    Active = active,
                }
            );

        /// <summary>
        /// Write a message into the reboot queue
        /// </summary>
        /// <param name="requestId">The request id for log correlation</param>
        /// <param name="id">The server id</param>
        /// <param name="vmName">The vm name</param>
        public async Task RebootServerAsync(string requestId, int id, string vmName) =>
            await WriteMessageAsync(
                "restart",
                new OperationMessage
                {
                    RequestId = requestId,
                    Id = id,
                    VMName = vmName,
                }
            );

        /// <summary>
        /// Write a message into the destroy queue
        /// </summary>
        /// <param name="requestId">The request id for log correlation</param>
        /// <param name="id">The server id</param>
        /// <param name="vmName">The vm name</param>
        /// <param name="productName">The product name</param>
        /// <param name="productId">The product id</param>
        /// <param name="vmSize">The vm size</param>
        /// <param name="token">The radar authentication token</param>
        /// <param name="action">The action name 'RENAME' or 'RECONFIGURE'</param>
        public async Task ReconfigureServerAsync(
            string requestId,
            int id,
            string vmName,
            string productName,
            int productId,
            string vmSize,
            string token,
            string action
        ) =>
            await WriteMessageAsync(
                "configure",
                new ReconfigureMessage
                {
                    RequestId = requestId,
                    Id = id,
                    VMName = vmName,
                    ProductName = productName,
                    ProductId = productId,
                    VMSize = vmSize,
                    Token = token,
                    Action = action,
                }
            );
    }
}
