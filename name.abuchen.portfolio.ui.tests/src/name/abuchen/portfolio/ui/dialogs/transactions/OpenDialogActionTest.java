package name.abuchen.portfolio.ui.dialogs.transactions;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.junit.Test;

import name.abuchen.portfolio.ui.editor.AbstractFinanceView;

@SuppressWarnings("nls")
public class OpenDialogActionTest
{
    private static class ViewWithoutControl extends AbstractFinanceView
    {
        @Override
        protected String getDefaultTitle()
        {
            return "test view";
        }

        @Override
        protected Control createBody(Composite parent)
        {
            return null;
        }
    }

    @Test
    public void viewWithoutViewControlIsDisposed()
    {
        assertThat(new ViewWithoutControl().isDisposed(), is(true));
    }

    @Test
    public void runIsSkippedIfViewIsDisposed()
    {
        var action = new OpenDialogAction(new ViewWithoutControl(), "new transaction") //
                        .type(AccountTransactionDialog.class);

        // the view of this test has neither a control nor an injected eclipse
        // context: the test passes only if the first guard returns before run()
        // asks the control for its shell or creates the dialog through the
        // context
        action.run();
    }
}
