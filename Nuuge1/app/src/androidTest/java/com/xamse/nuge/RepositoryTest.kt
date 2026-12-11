package com.xamse.nuge

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xamse.nuge.core.NumberStatus
import com.xamse.nuge.core.Service
import com.xamse.nuge.data.NugeDb
import com.xamse.nuge.data.Prefs
import com.xamse.nuge.data.Repository
import com.xamse.nuge.data.RunState
import com.xamse.nuge.phone.Notifier
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Wuxuu u baahan yahay telefoon/emulator tijaabo ah: wuxuu tirtiraa settings-ka app-ka. */
@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: NugeDb
    private lateinit var repo: Repository

    @Before fun setUp() {
        context.getSharedPreferences("nuge", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, NugeDb::class.java).build()
        val prefs = Prefs(context)
        Service.values().forEach { s -> prefs.update(s) { it.copy(formatConfirmed = true, amount = "20000") } }
        repo = Repository(db, prefs, Notifier(context, prefs))
    }

    @After fun tearDown() = db.close()

    @Test fun duplicatesAreNotStored() = runBlocking {
        repo.addNumbers(Service.ZAAD, "634442120\n634442120")
        repo.addNumbers(Service.ZAAD, "634442120")
        assertEquals(1, repo.dao.numbers(Service.ZAAD).size)
    }

    @Test fun noSecondSendWhilePending() = runBlocking {
        repo.addNumbers(Service.ZAAD, "634442120\n634442121")
        assertNull(repo.start(Service.ZAAD))
        val first = repo.prepare(Service.ZAAD).getOrThrow()
        repo.begin(first)
        assertNull(repo.begin(first))
        assertEquals(true, repo.prepare(Service.ZAAD).isFailure)
    }

    @Test fun noFundsKeepsNumber() = runBlocking {
        repo.addNumbers(Service.EDAHAB, "654442120")
        repo.start(Service.EDAHAB)
        repo.begin(repo.prepare(Service.EDAHAB).getOrThrow())
        repo.captured("Dhaqdhaqaaqan laguma Guulaysan Sababtoo ah Hadhaa Kugu Filani Kuuguma Jiro")
        assertEquals(NumberStatus.NO_FUNDS, repo.dao.numbers(Service.EDAHAB).single().status)
        assertEquals(true, repo.prepare(Service.EDAHAB).isSuccess)
    }

    @Test fun dailyLimitStopsOnlyThatService() = runBlocking {
        repo.addNumbers(Service.ZAAD, "634442120")
        repo.addNumbers(Service.EDAHAB, "654442120")
        repo.start(Service.ZAAD)
        repo.start(Service.EDAHAB)
        repo.begin(repo.prepare(Service.EDAHAB).getOrThrow())
        repo.captured("Daily limit exceeded")
        assertEquals(RunState.STOPPED, repo.prefs.config(Service.EDAHAB).value.state)
        assertEquals(RunState.RUNNING, repo.prefs.config(Service.ZAAD).value.state)
    }
}
