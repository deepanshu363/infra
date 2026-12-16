namespace RadarBackend.Libraries
{
    public interface IBackgroundWorker : IHostedService
    {
        void Enqueue(Func<IServiceProvider, Task> task);
    }
}
