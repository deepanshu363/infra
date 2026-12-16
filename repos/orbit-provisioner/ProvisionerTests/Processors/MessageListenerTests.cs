using System.Text;
using System.Text.Json;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using Provisioner;
using Provisioner.Libraries;
using Provisioner.Models;
using Provisioner.Models.Operations;
using Provisioner.Processors;
using RabbitMQ.Client;
using RabbitMQ.Client.Events;

namespace ProvisionerTests.Consumers
{
    public class MessageListenerTests
    {
        private class TestBundle
        {
            public AutoSubstitute Mocker { get; } = new AutoSubstitute();
            public EventingBasicConsumer Consumer { get; }
            public ILogger<MessageListener<TestModel, IProcessor<TestModel>>> Logger { get; }
            public IProcessor<TestModel> Processor { get; }
            public IAmqpWrapper AmqpWrapper { get; }
            public MessageListener<TestModel, IProcessor<TestModel>> Listener { get; }

            public TestBundle()
            {
                Consumer = new EventingBasicConsumer(Mocker.GetSubstituteFor<IModel>());
                AmqpWrapper = Mocker.GetSubstituteFor<IAmqpWrapper>();
                Logger = Mocker.GetSubstituteFor<
                    ILogger<MessageListener<TestModel, IProcessor<TestModel>>>
                >();
                Processor = Mocker.GetSubstituteFor<IProcessor<TestModel>>();
                Processor.QueueName.Returns("test_queue");
                Processor.Action(Arg.Any<TestModel>()).Returns(Task.CompletedTask);
                Mocker
                    .GetSubstituteFor<IAmqpWrapper>()
                    .Consume(Arg.Any<string>())
                    .Returns((Mocker.GetSubstituteFor<IConnection>(), Consumer));
                Listener = new MessageListener<TestModel, IProcessor<TestModel>>(
                    AmqpWrapper,
                    Processor,
                    Logger
                );
            }
        }

        [Test]
        public async Task StartAsync_ShouldConsumeMessage_AndCallAction()
        {
            var bundle = new TestBundle();
            using var cts = new CancellationTokenSource();
            var runTask = bundle.Listener.Run(cts.Token);
            var payloadJson = JsonSerializer.Serialize(
                new TestModel { RequestId = "000", Value = "test-payload-value" }
            );
            bundle.Consumer.HandleBasicDeliver(
                "tag",
                1,
                false,
                "",
                "test_queue",
                null,
                new ReadOnlyMemory<byte>(Encoding.UTF8.GetBytes(payloadJson))
            );
            await bundle.Processor.Received(1).Action(Arg.Any<TestModel>());
            cts.Cancel();
            await runTask;
        }

        [Test]
        public void StartAsync_ShouldExitGracefullyOnCancellation()
        {
            var bundle = new TestBundle();
            using var cts = new CancellationTokenSource();
            cts.Cancel();
            Assert.DoesNotThrow(() => bundle.Listener.Run(cts.Token));
        }

        [Test]
        public async Task StartAsync_ShouldInitializeConsumer()
        {
            var bundle = new TestBundle();
            using var cts = new CancellationTokenSource();
            var runTask = bundle.Listener.Run(cts.Token);
            bundle.Mocker.GetSubstituteFor<IAmqpWrapper>().Received(1).Consume("test_queue");
            await bundle.Listener.StopAsync(cts.Token);
            cts.Cancel();
            await runTask;
        }

        [Test]
        public async Task StartAsync_ShouldReconnect_OnConnectionShutdown()
        {
            var bundle = new TestBundle();
            using var cts = new CancellationTokenSource();
            var connection = bundle.Mocker.GetSubstituteFor<IConnection>();
            var amqp = bundle.Mocker.GetSubstituteFor<IAmqpWrapper>();
            var runTask = bundle.Listener.Run(cts.Token);
            connection.ConnectionShutdown += Raise.EventWith(
                connection,
                new ShutdownEventArgs(ShutdownInitiator.Peer, 200, "Lost")
            );
            await Task.Delay(100);
            amqp.Received(2).Consume("test_queue");
            await bundle.Listener.StopAsync(cts.Token);
            cts.Cancel();
            await runTask;
        }
    }
}
