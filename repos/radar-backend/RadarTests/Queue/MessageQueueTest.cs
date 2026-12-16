using System.Text;
using System.Text.Json;
using NSubstitute;
using RabbitMQ.Client;
using RadarBackend.Models.Local.Provision.Messages;
using RadarBackend.Queue;
using RadarBackend.Queue.impl;

namespace RadarTests.Queue
{
    public class MessageQueueTest
    {
        private class TestBundle
        {
            public required IMessageQueueConnectionProvider Provider { get; set; }
            public required MessageQueue Queue { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var provider = Dependencies.GetInstance<IMessageQueueConnectionProvider>();
            return new TestBundle { Provider = provider, Queue = new MessageQueue(provider) };
        }

        private static string GetPayload(IChannel channel)
        {
            var call = channel.ReceivedCalls().Single(c => c.GetMethodInfo().Name == "BasicPublishAsync");
            var bytes = (ReadOnlyMemory<byte>)call.GetArguments()[4]!;
            return Encoding.UTF8.GetString(bytes.Span);
        }

        [Test]
        public async Task DestroyTest()
        {
            var bundle = GetBundle();
            await bundle.Queue.DestroyServerAsync("test trace id", 1801, "test vm name");
            var connection = await bundle.Provider.Received().GetConnectionAsync();
            var channel = await connection.Received().CreateChannelAsync();
            await channel.Received().QueueDeclareAsync("destroy", false, false, false, null);
            await channel
                .Received()
                .BasicPublishAsync(string.Empty, "destroy", false, Arg.Any<BasicProperties>(), Arg.Any<ReadOnlyMemory<byte>>());
            var payload = GetPayload(channel);
            Assert.AreEqual(
                JsonSerializer.Serialize(
                    new OperationMessage
                    {
                        RequestId = "test trace id",
                        Id = 1801,
                        VMName = "test vm name",
                    }
                ),
                payload
            );
        }

        [Test]
        public async Task ProvisionTest()
        {
            var bundle = GetBundle();
            await bundle.Queue.ProvisionServerAsync(
                "test trace id",
                1801,
                "test vm name",
                "test product name",
                1501,
                "small",
                "test token",
                "PROVISION",
                "test template name",
                "test template version",
                true
            );
            var connection = await bundle.Provider.Received().GetConnectionAsync();
            var channel = await connection.Received().CreateChannelAsync();
            await channel.Received().QueueDeclareAsync("provision", false, false, false, null);
            await channel
                .Received()
                .BasicPublishAsync(string.Empty, "provision", false, Arg.Any<BasicProperties>(), Arg.Any<ReadOnlyMemory<byte>>());
            var payload = GetPayload(channel);
            Assert.AreEqual(
                JsonSerializer.Serialize(
                    new ProvisionMessage
                    {
                        RequestId = "test trace id",
                        Id = 1801,
                        VMName = "test vm name",
                        ProductName = "test product name",
                        ProductId = 1501,
                        VMSize = "small",
                        Token = "test token",
                        Action = "PROVISION",
                        Name = "test template name",
                        Version = "test template version",
                        Active = true,
                    }
                ),
                payload
            );
        }

        [Test]
        public async Task RebootTest()
        {
            var bundle = GetBundle();
            await bundle.Queue.RebootServerAsync("test trace id", 1801, "test vm name");
            var connection = await bundle.Provider.Received().GetConnectionAsync();
            var channel = await connection.Received().CreateChannelAsync();
            await channel.Received().QueueDeclareAsync("restart", false, false, false, null);
            await channel
                .Received()
                .BasicPublishAsync(string.Empty, "restart", false, Arg.Any<BasicProperties>(), Arg.Any<ReadOnlyMemory<byte>>());
            var payload = GetPayload(channel);
            Assert.AreEqual(
                JsonSerializer.Serialize(
                    new OperationMessage
                    {
                        RequestId = "test trace id",
                        Id = 1801,
                        VMName = "test vm name",
                    }
                ),
                payload
            );
        }

        [Test]
        public async Task ReconfigureTest()
        {
            var bundle = GetBundle();
            await bundle.Queue.ReconfigureServerAsync(
                "test trace id",
                1801,
                "test vm name",
                "test product name",
                1501,
                "small",
                "test token",
                "RECONFIGURE"
            );
            var connection = await bundle.Provider.Received().GetConnectionAsync();
            var channel = await connection.Received().CreateChannelAsync();
            await channel.Received().QueueDeclareAsync("configure", false, false, false, null);
            await channel
                .Received()
                .BasicPublishAsync(string.Empty, "configure", false, Arg.Any<BasicProperties>(), Arg.Any<ReadOnlyMemory<byte>>());
            var payload = GetPayload(channel);
            Assert.AreEqual(
                JsonSerializer.Serialize(
                    new ReconfigureMessage
                    {
                        RequestId = "test trace id",
                        Id = 1801,
                        VMName = "test vm name",
                        ProductName = "test product name",
                        ProductId = 1501,
                        VMSize = "small",
                        Token = "test token",
                        Action = "RECONFIGURE",
                    }
                ),
                payload
            );
        }
    }
}
