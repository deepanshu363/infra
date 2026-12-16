using RabbitMQ.Client;

namespace RadarBackend.Queue.impl
{
    /// <summary>
    /// Provides a single instance of the connection to the provisioner message queue.
    /// </summary>
    /// <param name="factory">The factory to get the connection from</param>
    public class MessageQueueConnectionProvider(IConnectionFactory factory) : IMessageQueueConnectionProvider, IDisposable
    {
        private IConnection? connection;
        private readonly SemaphoreSlim semaphore = new(1, 1);

        public async Task<IConnection> GetConnectionAsync()
        {
            if (connection is { IsOpen: true })
            {
                return connection;
            }
            await semaphore.WaitAsync();
            try
            {
                if (connection is { IsOpen: true })
                {
                    return connection;
                }
                connection = await factory.CreateConnectionAsync();
                return connection;
            }
            finally
            {
                semaphore.Release();
            }
        }

        public void Dispose()
        {
            connection?.CloseAsync().GetAwaiter().GetResult();
            connection?.Dispose();
            semaphore.Dispose();
            GC.SuppressFinalize(this);
        }
    }
}
