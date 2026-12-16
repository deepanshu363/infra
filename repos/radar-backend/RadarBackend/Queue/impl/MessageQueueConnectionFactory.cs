using RabbitMQ.Client;
using RadarBackend.Configuration;

namespace RadarBackend.Queue.impl
{
    /// <summary>
    /// Over-ride for the IConnectionFactory that returns a pre-configured
    /// factory for connecting to the provisioner rabbitmq instance.
    /// </summary>
    public class MessageQueueConnectionFactory(IIntegrationConfiguration config) : IConnectionFactory
    {
        private readonly ConnectionFactory factory = new ConnectionFactory
        {
            HostName = config.ProvisionerMessageQueueHostname,
            UserName = config.ProvisionerMessageQueueUsername,
            Password = config.ProvisionerMessageQueuePassword,
            AutomaticRecoveryEnabled = true,
        };

        public IDictionary<string, object?> ClientProperties
        {
            get => factory.ClientProperties;
            set => factory.ClientProperties = value;
        }
        public string Password
        {
            get => factory.Password;
            set => factory.Password = value;
        }
        public ushort RequestedChannelMax
        {
            get => factory.RequestedChannelMax;
            set => factory.RequestedChannelMax = value;
        }
        public uint RequestedFrameMax
        {
            get => factory.RequestedFrameMax;
            set => factory.RequestedFrameMax = value;
        }
        public TimeSpan RequestedHeartbeat
        {
            get => factory.RequestedHeartbeat;
            set => factory.RequestedHeartbeat = value;
        }
        public string UserName
        {
            get => factory.UserName;
            set => factory.UserName = value;
        }
        public string VirtualHost
        {
            get => factory.VirtualHost;
            set => factory.VirtualHost = value;
        }
        public ICredentialsProvider? CredentialsProvider
        {
            get => factory.CredentialsProvider;
            set => factory.CredentialsProvider = value;
        }
        public Uri Uri
        {
            get => factory.Uri;
            set => factory.Uri = value;
        }
        public string? ClientProvidedName
        {
            get => factory.ClientProvidedName;
            set => factory.ClientProvidedName = value;
        }
        public TimeSpan HandshakeContinuationTimeout
        {
            get => factory.HandshakeContinuationTimeout;
            set => factory.HandshakeContinuationTimeout = value;
        }
        public TimeSpan ContinuationTimeout
        {
            get => factory.ContinuationTimeout;
            set => factory.ContinuationTimeout = value;
        }
        public ushort ConsumerDispatchConcurrency
        {
            get => factory.ConsumerDispatchConcurrency;
            set => factory.ConsumerDispatchConcurrency = value;
        }

        public IAuthMechanismFactory? AuthMechanismFactory(IEnumerable<string> mechanismNames)
        {
            return factory.AuthMechanismFactory(mechanismNames);
        }

        public Task<IConnection> CreateConnectionAsync(CancellationToken token = default) => factory.CreateConnectionAsync(token);

        public Task<IConnection> CreateConnectionAsync(string clientProvidedName, CancellationToken cancellationToken = default)
        {
            return factory.CreateConnectionAsync(clientProvidedName, cancellationToken);
        }

        public Task<IConnection> CreateConnectionAsync(IEnumerable<string> hostnames, CancellationToken cancellationToken = default)
        {
            return factory.CreateConnectionAsync(hostnames, cancellationToken);
        }

        public Task<IConnection> CreateConnectionAsync(
            IEnumerable<string> hostnames,
            string clientProvidedName,
            CancellationToken cancellationToken = default
        )
        {
            return factory.CreateConnectionAsync(hostnames, clientProvidedName, cancellationToken);
        }

        public Task<IConnection> CreateConnectionAsync(
            IEnumerable<AmqpTcpEndpoint> endpoints,
            CancellationToken cancellationToken = default
        )
        {
            return factory.CreateConnectionAsync(endpoints, cancellationToken);
        }

        public Task<IConnection> CreateConnectionAsync(
            IEnumerable<AmqpTcpEndpoint> endpoints,
            string clientProvidedName,
            CancellationToken cancellationToken = default
        )
        {
            return factory.CreateConnectionAsync(endpoints, clientProvidedName, cancellationToken);
        }
    }
}
