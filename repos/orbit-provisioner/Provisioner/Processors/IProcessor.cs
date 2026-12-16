using Provisioner.Libraries;
using Provisioner.Models.Operations;

namespace Provisioner.Processors
{
    public interface IProcessor<T>
        where T : WithTrace
    {
        string QueueName { get; }
        Task Action(T payload);
    }
}
