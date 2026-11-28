using Nelian.Platform;

namespace Nelian.Services.UI.NotificationService
{
    internal static class NotificationProvider
    {
        public static void CreateNotification(string message, string altmessage)
        {
            AppHost.Toast(message, altmessage);
        }
    }
}
