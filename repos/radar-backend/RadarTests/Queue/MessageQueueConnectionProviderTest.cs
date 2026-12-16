using NSubstitute;
using RabbitMQ.Client;
using RadarBackend.Libraries;
using RadarBackend.Queue.impl;

namespace RadarTests.Queue
{
    public class MessageQueueConnectionProviderTest
    {
        private class TestBundle
        {
            public required IConnectionFactory Factory { get; set; }
            public required MessageQueueConnectionProvider Provider { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var factory = Substitute.For<IConnectionFactory>();
            return new TestBundle { Factory = factory, Provider = new MessageQueueConnectionProvider(factory) };
        }

        [Test]
        public async Task GetConnectionAsyncCreatesNewConnectionTest()
        {
            var bundle = GetBundle();
            var mockConnection = Substitute.For<IConnection>();
            mockConnection.IsOpen.Returns(true);
            bundle.Factory.CreateConnectionAsync().Returns(Task.FromResult(mockConnection));
            var result = await bundle.Provider.GetConnectionAsync();
            Assert.AreEqual(result, mockConnection);
            await bundle.Factory.Received(1).CreateConnectionAsync();
        }

        [Test]
        public async Task GetConnectionAsyncReturnsExistingOpenConnectionTest()
        {
            var bundle = GetBundle();
            var mockConnection = Substitute.For<IConnection>();
            mockConnection.IsOpen.Returns(true);
            bundle.Factory.CreateConnectionAsync().Returns(Task.FromResult(mockConnection));
            await bundle.Provider.GetConnectionAsync();
            var result = await bundle.Provider.GetConnectionAsync();
            Assert.That(result, Is.EqualTo(mockConnection));
            await bundle.Factory.Received(1).CreateConnectionAsync();
        }

        [Test]
        public async Task GetConnectionAsyncCreatesNewConnectionIfClosedTest()
        {
            var bundle = GetBundle();
            var firstConnection = Substitute.For<IConnection>();
            firstConnection.IsOpen.Returns(false);
            var secondConnection = Substitute.For<IConnection>();
            secondConnection.IsOpen.Returns(true);
            bundle.Factory.CreateConnectionAsync().Returns(Task.FromResult(firstConnection), Task.FromResult(secondConnection));
            var conn1 = await bundle.Provider.GetConnectionAsync();
            var conn2 = await bundle.Provider.GetConnectionAsync();
            Assert.AreEqual(conn1, firstConnection);
            Assert.AreEqual(conn2, secondConnection);
            await bundle.Factory.Received(2).CreateConnectionAsync();
        }

        [Test]
        public async Task DisposeTest()
        {
            var bundle = GetBundle();
            var mockConnection = Substitute.For<IConnection>();
            mockConnection.IsOpen.Returns(true);
            mockConnection.CloseAsync().Returns(Task.CompletedTask);
            bundle.Factory.CreateConnectionAsync().Returns(Task.FromResult(mockConnection));
            await bundle.Provider.GetConnectionAsync();
            bundle.Provider.Dispose();
            await mockConnection.Received(1).CloseAsync();
            mockConnection.Received(1).Dispose();
        }
    }
}
