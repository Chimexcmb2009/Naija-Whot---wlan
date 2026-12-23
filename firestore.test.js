const test = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'gen-lang-client-0996731832';
const RULES = fs.readFileSync('firestore.rules', 'utf8');

let testEnv;

function validProfile(uid, overrides = {}) {
  const now = new Date();
  return {
    userId: uid,
    nickname: 'NaijaChamp',
    avatarIndex: 0,
    region: 'NG',
    eloRating: 1000,
    wins: 0,
    losses: 0,
    tournamentsWon: 0,
    level: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides
  };
}

function validRoom(hostId, overrides = {}) {
  const now = new Date();
  return {
    roomName: 'Lagos VIP Table',
    roomCode: 'WHOT42',
    hostId,
    hostName: 'Host',
    status: 'WAITING',
    isPublic: true,
    isRanked: true,
    maxPlayers: 4,
    memberUids: [hostId],
    playersData: [
      {
        uid: hostId,
        name: 'Host',
        avatarIndex: 0,
        eloRating: 1000,
        cardCount: 0,
        isHost: true,
        isAi: false,
        isConnected: true,
        announcedLastCard: false
      }
    ],
    activeShape: 'CIRCLE',
    topCardShape: 'CIRCLE',
    topCardNumber: 1,
    currentPlayerIndex: 0,
    marketCount: 54,
    pendingPickCount: 0,
    pendingAttackType: 'NONE',
    roundNumber: 1,
    eventSequence: 1,
    bannerTitle: 'Waiting for players',
    bannerSubtitle: 'Room code: WHOT42',
    createdAt: now,
    updatedAt: now,
    ...overrides
  };
}

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: RULES,
      host: '127.0.0.1',
      port: 8085
    }
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test('unauthenticated users are denied everywhere', async () => {
  const anon = testEnv.unauthenticatedContext().firestore();
  await assertFails(anon.collection('online_profiles').doc('u1').get());
  await assertFails(anon.collection('online_rooms').doc('r1').get());
  await assertFails(anon.collection('online_profiles').doc('u1').set(validProfile('u1')));
});

test('online_profiles enforces owner write and allows signed-in leaderboard read', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();
  const bob = testEnv.authenticatedContext('bob').firestore();

  await assertSucceeds(alice.collection('online_profiles').doc('alice').set(validProfile('alice')));
  await assertSucceeds(bob.collection('online_profiles').doc('alice').get());
  await assertSucceeds(bob.collection('online_profiles').orderBy('eloRating', 'desc').get());

  await assertFails(bob.collection('online_profiles').doc('alice').update({ nickname: 'Hacked', updatedAt: new Date() }));
  await assertFails(bob.collection('online_profiles').doc('alice').delete());

  await assertFails(alice.collection('online_profiles').doc('alice').update({ eloRating: 9999, updatedAt: new Date() }));
  await assertFails(alice.collection('online_profiles').doc('alice').update({ userId: 'bob', updatedAt: new Date() }));

  await assertSucceeds(
    alice.collection('online_profiles').doc('alice').update({
      nickname: 'QueenOfWhot',
      eloRating: 1420,
      wins: 12,
      photoUrl: 'https://res.cloudinary.com/demo/image/upload/v1/naija_whot/avatars/player_alice.jpg',
      updatedAt: new Date()
    })
  );

  // Reject insecure http:// URL or oversized URL
  await assertFails(
    alice.collection('online_profiles').doc('alice').update({
      photoUrl: 'http://res.cloudinary.com/demo/image/upload/avatar.jpg',
      updatedAt: new Date()
    })
  );
  await assertFails(
    alice.collection('online_profiles').doc('alice').update({
      photoUrl: 'https://res.cloudinary.com/' + 'a'.repeat(520),
      updatedAt: new Date()
    })
  );

  // Allow owner to remove photo fields cleanly
  await assertSucceeds(
    alice.collection('online_profiles').doc('alice').update({
      photoUrl: null,
      photoBase64: null,
      updatedAt: new Date()
    })
  );
});

test('online_rooms create, join, move, and terminal CLOSED lock', async () => {
  const host = testEnv.authenticatedContext('host1').firestore();
  const guest = testEnv.authenticatedContext('guest1').firestore();
  const outsider = testEnv.authenticatedContext('outsider1').firestore();

  const roomRefHost = host.collection('online_rooms').doc('room_abc123');
  const roomRefGuest = guest.collection('online_rooms').doc('room_abc123');
  const roomRefOutsider = outsider.collection('online_rooms').doc('room_abc123');

  await assertFails(guest.collection('online_rooms').doc('room_spoof').set(validRoom('host1')));
  await assertSucceeds(roomRefHost.set(validRoom('host1')));

  await assertSucceeds(guest.collection('online_rooms').where('status', '==', 'WAITING').get());
  await assertSucceeds(
    roomRefGuest.update({
      memberUids: ['host1', 'guest1'],
      playersData: [
        { uid: 'host1', name: 'Host', avatarIndex: 0, eloRating: 1000, cardCount: 0, isHost: true, isAi: false, isConnected: true, announcedLastCard: false },
        { uid: 'guest1', name: 'Chinedu', avatarIndex: 1, eloRating: 1080, cardCount: 0, isHost: false, isAi: false, isConnected: true, announcedLastCard: false }
      ],
      bannerTitle: 'Chinedu joined',
      bannerSubtitle: '2 slot(s) remaining',
      eventSequence: 2,
      updatedAt: new Date()
    })
  );

  await assertFails(roomRefGuest.update({ status: 'PLAYING', updatedAt: new Date() }));

  await assertSucceeds(
    roomRefHost.update({
      status: 'PLAYING',
      topCardShape: 'TRIANGLE',
      topCardNumber: 7,
      activeShape: 'TRIANGLE',
      eventSequence: 3,
      updatedAt: new Date()
    })
  );

  await assertSucceeds(
    roomRefGuest.update({
      topCardShape: 'TRIANGLE',
      topCardNumber: 2,
      activeShape: 'TRIANGLE',
      pendingPickCount: 2,
      pendingAttackType: 'PICK_TWO',
      penaltyRuleMode: 'CANCEL_ON_DEFENSE',
      currentPlayerIndex: 0,
      lastMoverId: 'guest1',
      lastMovedCardShape: 'TRIANGLE',
      lastMovedCardNumber: 2,
      lastMoveIsDraw: false,
      lastMoveDrawCount: 0,
      bannerEffect: 'PICK_TWO',
      voiceEventId: 'ev_guest_pick2_1',
      voiceEventType: 'SPECIAL_CARD',
      voiceEventPhrase: 'Pick two!',
      voiceEventActor: 'Chinedu',
      voiceEventDetail: 'PICK_TWO',
      voiceEventTimeMs: Date.now(),
      eventSequence: 4,
      updatedAt: new Date()
    })
  );

  // Verify hostUserId/hostUsername separation and rejection of invalid penaltyRuleMode
  await assertSucceeds(
    roomRefHost.update({
      hostUserId: 'host1',
      hostUsername: 'HostKing',
      matchStartTimeMs: Date.now() - 5000,
      matchDurationMs: 5000,
      eventSequence: 5,
      updatedAt: new Date()
    })
  );
  await assertFails(
    roomRefHost.update({
      penaltyRuleMode: 'INVALID_MODE',
      eventSequence: 6,
      updatedAt: new Date()
    })
  );

  await assertFails(
    roomRefOutsider.update({
      topCardNumber: 20,
      eventSequence: 5,
      updatedAt: new Date()
    })
  );

  await assertSucceeds(roomRefHost.update({ status: 'CLOSED', updatedAt: new Date() }));
  await assertFails(roomRefHost.update({ status: 'PLAYING', updatedAt: new Date() }));
});

test('private hands subcollection prevents players from peeking at opponents', async () => {
  const host = testEnv.authenticatedContext('host1').firestore();
  const guest = testEnv.authenticatedContext('guest1').firestore();
  const outsider = testEnv.authenticatedContext('outsider1').firestore();

  await assertSucceeds(
    host.collection('online_rooms').doc('room_hand1').set(
      validRoom('host1', { memberUids: ['host1', 'guest1'] })
    )
  );

  await assertSucceeds(
    host.collection('online_rooms').doc('room_hand1').collection('hands').doc('guest1').set({
      ownerId: 'guest1',
      roomId: 'room_hand1',
      memberUids: ['host1', 'guest1'],
      cards: [{ id: 'circle_1', shape: 'CIRCLE', number: 1 }],
      updatedAt: new Date()
    })
  );

  await assertSucceeds(
    host.collection('online_rooms').doc('room_hand1').collection('hands').doc('host1').set({
      ownerId: 'host1',
      roomId: 'room_hand1',
      memberUids: ['host1', 'guest1'],
      cards: [{ id: 'star_7', shape: 'STAR', number: 7 }],
      updatedAt: new Date()
    })
  );

  await assertSucceeds(guest.collection('online_rooms').doc('room_hand1').collection('hands').doc('guest1').get());
  await assertSucceeds(
    guest.collection('online_rooms').doc('room_hand1').collection('hands').doc('guest1').update({
      cards: [],
      updatedAt: new Date()
    })
  );

  await assertFails(guest.collection('online_rooms').doc('room_hand1').collection('hands').doc('host1').get());
  await assertFails(outsider.collection('online_rooms').doc('room_hand1').collection('hands').doc('guest1').get());
  await assertFails(outsider.collection('online_rooms').doc('room_hand1').collection('hands').doc('guest1').update({ cards: [], updatedAt: new Date() }));
});
