using System.Threading.Channels;

namespace RadarBackend.Libraries.impl
{
    public class BackgroundWorker(IServiceProvider serviceProvider, ILogger<BackgroundWorker> logger) : BackgroundService, IBackgroundWorker
    {
        private readonly Channel<Func<IServiceProvider, Task>> channel = Channel.CreateUnbounded<Func<IServiceProvider, Task>>();

        public void Enqueue(Func<IServiceProvider, Task> task) => channel.Writer.TryWrite(task);

        protected override async Task ExecuteAsync(CancellationToken token)
        {
            await foreach (var task in channel.Reader.ReadAllAsync(token))
            {
                try
                {
                    using var scope = serviceProvider.CreateScope();
                    await task(scope.ServiceProvider);
                }
                catch (Exception e)
                {
                    logger.LogError(e, "Failed to execute background task");
                }
            }
        }
    }
}
