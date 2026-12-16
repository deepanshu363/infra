namespace RadarBackend.Actions
{
    public interface IActionFactory
    {
        IAction CreateAction(string typeName);
    }
}
