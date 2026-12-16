using RabbitMQ.Client;

namespace RadarBackend.Queue
{
    public interface IMessageQueueConnectionProvider
    {
        Task<IConnection> GetConnectionAsync();
    }
}
